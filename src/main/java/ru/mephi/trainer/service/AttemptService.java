package ru.mephi.trainer.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import ru.mephi.trainer.domain.Attempt;
import ru.mephi.trainer.domain.Task;
import ru.mephi.trainer.domain.TaskOption;
import ru.mephi.trainer.domain.TaskType;
import ru.mephi.trainer.exception.ApiException;
import ru.mephi.trainer.grader.AnswerPayload;
import ru.mephi.trainer.grader.GradeResult;
import ru.mephi.trainer.grader.GraderRegistry;
import ru.mephi.trainer.repository.AttemptRepository;
import ru.mephi.trainer.repository.ProgressRepository;
import ru.mephi.trainer.repository.TaskRepository;
import ru.mephi.trainer.repository.UserRepository;
import org.jdbi.v3.core.Jdbi;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.jdbi.v3.core.Handle;

public class AttemptService {

    private final Jdbi jdbi;
    private final TaskRepository tasks;
    private final AttemptRepository attempts;
    private final ProgressRepository progress;
    private final UserRepository users;
    private final GraderRegistry graders;
    private final ObjectMapper mapper;

    public AttemptService(Jdbi jdbi,
                          TaskRepository tasks,
                          AttemptRepository attempts,
                          ProgressRepository progress,
                          UserRepository users,
                          GraderRegistry graders,
                          ObjectMapper mapper) {
        this.jdbi = jdbi;
        this.tasks = tasks;
        this.attempts = attempts;
        this.progress = progress;
        this.users = users;
        this.graders = graders;
        this.mapper = mapper;
    }

    /**
     * Главный метод бизнес-логики: оценить ответ и зафиксировать прогресс.
     * Транзакционно, идемпотентно по содержанию: повторные одинаковые попытки
     * допустимы, лучшая удерживается в user_task_progress.
     */
    public SubmitResult submit(long userId, long taskId, JsonNode rawPayload) {
        return jdbi.inTransaction(h -> {
            Task task = tasks.findById(h, taskId)
                    .orElseThrow(() -> new ApiException(404, "task not found"));
            List<TaskOption> options = task.type() == TaskType.TEST
                    ? tasks.findOptions(h, taskId)
                    : List.of();

            AnswerPayload answer = parsePayload(task.type(), rawPayload);
            GradeResult grade = graders.forType(task.type()).grade(task, options, answer);
            String payloadJson = serialize(rawPayload);

            Instant now = Instant.now();
            long attemptId = attempts.create(h, userId, taskId,
                    grade.status(), grade.score(), payloadJson, grade.feedback(), now);

            int oldBest = progress.currentBestScore(h, userId, taskId);
            progress.upsert(h, userId, taskId, grade.score(), attemptId);
            int delta = Math.max(0, grade.score() - oldBest);
            if (delta > 0) {
                users.addToTotalScore(h, userId, delta);
            }

            Attempt saved = attempts.findById(h, attemptId).orElseThrow();
            return new SubmitResult(saved, oldBest, Math.max(oldBest, grade.score()), delta);
        });
    }

    public List<Attempt> listMine(long userId, int limit) {
        return jdbi.withHandle(h -> attempts.findByUser(h, userId, limit));
    }

    public Attempt getMine(long userId, long attemptId) {
        Attempt a = jdbi.withHandle((Handle h) -> attempts.findById(h, attemptId))
                .orElseThrow(() -> new ApiException(404, "attempt not found"));
        if (a.userId() != userId) throw new ApiException(404, "attempt not found");
        return a;
    }

    private AnswerPayload parsePayload(TaskType type, JsonNode body) {
        if (body == null || body.isNull()) {
            throw new ApiException(400, "request body is required");
        }
        try {
            return switch (type) {
                case TEST -> {
                    JsonNode arr = body.path("selectedOptionIds");
                    if (!arr.isArray()) throw new ApiException(400, "selectedOptionIds must be array");
                    List<Long> ids = new ArrayList<>(arr.size());
                    for (JsonNode n : arr) ids.add(n.asLong());
                    yield new AnswerPayload.Test(ids);
                }
                case BUG_HUNT -> {
                    JsonNode arr = body.path("foundMarkers");
                    if (!arr.isArray()) throw new ApiException(400, "foundMarkers must be array");
                    List<String> markers = new ArrayList<>(arr.size());
                    for (JsonNode n : arr) markers.add(n.asText());
                    yield new AnswerPayload.BugHunt(markers);
                }
                case OPEN -> new AnswerPayload.Open(body.path("text").asText(""));
            };
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            throw new ApiException(400, "invalid payload: " + e.getMessage());
        }
    }

    private String serialize(JsonNode body) {
        try { return mapper.writeValueAsString(body); }
        catch (Exception e) { throw new ApiException(400, "cannot serialize payload"); }
    }

    public record SubmitResult(Attempt attempt, int previousBestScore, int newBestScore, int totalScoreDelta) {}
}
