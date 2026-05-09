package ru.mephi.trainer.it;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import ru.mephi.trainer.domain.AttemptStatus;
import ru.mephi.trainer.domain.Task;
import ru.mephi.trainer.domain.TaskOption;
import ru.mephi.trainer.domain.TaskType;
import ru.mephi.trainer.domain.User;

import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class SubmitFlowIT extends BaseIntegrationTest {

    private long registerUser(String name) {
        return authService.register(name, "secret123").user().id();
    }

    private Task firstTaskOfType(TaskType type) {
        return jdbi.withHandle(h -> h.createQuery(
                "SELECT * FROM tasks WHERE type = :t ORDER BY id LIMIT 1")
                .bind("t", type.name())
                .map(ru.mephi.trainer.repository.RowMappers.task())
                .one());
    }

    private List<TaskOption> options(long taskId) {
        return jdbi.withHandle(h -> taskRepo.findOptions(h, taskId));
    }

    private JsonNode testAnswer(List<Long> ids) {
        ObjectNode root = mapper.createObjectNode();
        ArrayNode arr = root.putArray("selectedOptionIds");
        ids.forEach(arr::add);
        return root;
    }

    private JsonNode bugAnswer(List<String> markers) {
        ObjectNode root = mapper.createObjectNode();
        ArrayNode arr = root.putArray("foundMarkers");
        markers.forEach(arr::add);
        return root;
    }

    private JsonNode openAnswer(String text) {
        ObjectNode root = mapper.createObjectNode();
        root.put("text", text);
        return root;
    }

    // ---------------------------------------------------------------- TEST

    @Test
    void test_correct_answer_awards_full_score_and_updates_total() {
        long uid = registerUser("alice");
        Task task = firstTaskOfType(TaskType.TEST);
        List<Long> correctIds = options(task.id()).stream()
                .filter(TaskOption::isCorrect)
                .map(TaskOption::id)
                .collect(Collectors.toList());

        var r = attemptService.submit(uid, task.id(), testAnswer(correctIds));
        assertEquals(AttemptStatus.CORRECT, r.attempt().status());
        assertEquals(task.points(), r.attempt().score());
        assertEquals(0, r.previousBestScore());
        assertEquals(task.points(), r.newBestScore());
        assertEquals(task.points(), r.totalScoreDelta());

        User refreshed = jdbi.withHandle(h -> userRepo.findById(h, uid)).orElseThrow();
        assertEquals(task.points(), refreshed.totalScore());
    }

    @Test
    void test_wrong_answer_zero_score_no_total_delta() {
        long uid = registerUser("bob");
        Task task = firstTaskOfType(TaskType.TEST);
        var r = attemptService.submit(uid, task.id(), testAnswer(List.of()));
        assertEquals(AttemptStatus.INCORRECT, r.attempt().status());
        assertEquals(0, r.attempt().score());
        assertEquals(0, r.totalScoreDelta());
    }

    // ------------------------------------------------------- BUG_HUNT

    @Test
    void bug_hunt_partial_credit_and_total_score_grows_with_best() {
        long uid = registerUser("carol");
        Task task = firstTaskOfType(TaskType.BUG_HUNT);
        List<String> markers = task.expectedMarkers();
        assertFalse(markers.isEmpty());

        // Первая попытка: только 1 правильный из всех
        var first = attemptService.submit(uid, task.id(), bugAnswer(List.of(markers.get(0))));
        assertEquals(AttemptStatus.PARTIAL, first.attempt().status());
        assertTrue(first.attempt().score() > 0 && first.attempt().score() < task.points());
        int firstScore = first.attempt().score();

        // Вторая попытка: все правильные → полный балл; total_score должен увеличиться на (full - firstScore)
        var second = attemptService.submit(uid, task.id(), bugAnswer(markers));
        assertEquals(AttemptStatus.CORRECT, second.attempt().status());
        assertEquals(task.points(), second.attempt().score());
        assertEquals(firstScore, second.previousBestScore());
        assertEquals(task.points(), second.newBestScore());
        assertEquals(task.points() - firstScore, second.totalScoreDelta());

        User u = jdbi.withHandle(h -> userRepo.findById(h, uid)).orElseThrow();
        assertEquals(task.points(), u.totalScore());
    }

    @Test
    void worse_attempt_does_not_decrease_best_or_total() {
        long uid = registerUser("dave");
        Task task = firstTaskOfType(TaskType.BUG_HUNT);
        List<String> markers = task.expectedMarkers();

        var ok = attemptService.submit(uid, task.id(), bugAnswer(markers));
        int best = ok.attempt().score();

        var worse = attemptService.submit(uid, task.id(), bugAnswer(List.of()));
        assertEquals(0, worse.attempt().score());
        assertEquals(best, worse.previousBestScore());
        assertEquals(best, worse.newBestScore());
        assertEquals(0, worse.totalScoreDelta());
    }

    // ------------------------------------------------------- OPEN

    @Test
    void open_with_expected_correct_answer_gets_full_score() {
        long uid = registerUser("eve");
        Task task = jdbi.withHandle(h -> h.createQuery(
                "SELECT * FROM tasks WHERE type='OPEN' AND expected_open_answer IS NOT NULL ORDER BY id LIMIT 1")
                .map(ru.mephi.trainer.repository.RowMappers.task())
                .one());

        var r = attemptService.submit(uid, task.id(), openAnswer(task.expectedOpenAnswer()));
        assertEquals(AttemptStatus.CORRECT, r.attempt().status());
        assertEquals(task.points(), r.attempt().score());
    }

    @Test
    void open_without_expected_answer_goes_to_pending_review() {
        long uid = registerUser("frank");
        Task task = jdbi.withHandle(h -> h.createQuery(
                "SELECT * FROM tasks WHERE type='OPEN' AND expected_open_answer IS NULL ORDER BY id LIMIT 1")
                .map(ru.mephi.trainer.repository.RowMappers.task())
                .one());

        var r = attemptService.submit(uid, task.id(), openAnswer("Любой содержательный ответ."));
        assertEquals(AttemptStatus.PENDING_REVIEW, r.attempt().status());
        assertEquals(0, r.attempt().score());
        assertEquals(0, r.totalScoreDelta());
    }

    // ------------------------------------------------------- DASHBOARD

    @Test
    void dashboard_reflects_progress_and_total_score() {
        long uid = registerUser("gina");
        Task test = firstTaskOfType(TaskType.TEST);
        List<Long> correct = options(test.id()).stream()
                .filter(TaskOption::isCorrect)
                .map(TaskOption::id)
                .toList();
        attemptService.submit(uid, test.id(), testAnswer(correct));

        var dash = progressService.dashboard(uid);
        assertEquals("gina", dash.user().username());
        assertEquals(test.points(), dash.user().totalScore());

        boolean someTrainerHasSolved = dash.trainers().stream()
                .anyMatch(t -> t.progress().solvedTasks() > 0);
        assertTrue(someTrainerHasSolved);
    }
}
