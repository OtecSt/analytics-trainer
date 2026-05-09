package ru.mephi.trainer.web.dto;

import com.fasterxml.jackson.databind.JsonNode;
import ru.mephi.trainer.domain.*;
import ru.mephi.trainer.repository.ProgressRepository;
import ru.mephi.trainer.repository.UserRepository;
import ru.mephi.trainer.service.AttemptService;
import ru.mephi.trainer.service.ProgressService;
import ru.mephi.trainer.service.TrainerService;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class Dtos {

    private Dtos() {}

    // ----------------- requests
    public record AuthRequest(String username, String password) {}
    public record SubmitAttemptRequest(JsonNode answer) {}

    // ----------------- responses
    public record ErrorResponse(int status, String message, Instant timestamp) {
        public static ErrorResponse of(int s, String m) { return new ErrorResponse(s, m, Instant.now()); }
    }

    public record UserResponse(long id, String username, Role role, int totalScore, Instant createdAt) {
        public static UserResponse of(User u) {
            return new UserResponse(u.id(), u.username(), u.role(), u.totalScore(), u.createdAt());
        }
    }

    public record AuthResponse(String token, UserResponse user) {
        public static AuthResponse of(String token, User u) { return new AuthResponse(token, UserResponse.of(u)); }
    }

    public record TrainerProgressResponse(int totalTasks, int solvedTasks, int earnedScore, int maxScore) {
        public static TrainerProgressResponse of(ProgressRepository.TrainerProgressRow r) {
            return new TrainerProgressResponse(r.totalTasks(), r.solvedTasks(), r.earnedScore(), r.maxScore());
        }
    }

    public record TrainerListItemResponse(long id, String slug, String title, String description,
                                          int position, TrainerProgressResponse progress) {
        public static TrainerListItemResponse of(TrainerService.TrainerWithProgress tp) {
            Trainer t = tp.trainer();
            return new TrainerListItemResponse(t.id(), t.slug(), t.title(), t.description(), t.position(),
                    TrainerProgressResponse.of(tp.progress()));
        }
    }

    public record TaskListItemResponse(long id, TaskType type, String title, int points, int position) {
        public static TaskListItemResponse of(Task t) {
            return new TaskListItemResponse(t.id(), t.type(), t.title(), t.points(), t.position());
        }
    }

    public record TrainerDetailsResponse(long id, String slug, String title, String description,
                                         int position, TrainerProgressResponse progress,
                                         List<TaskListItemResponse> tasks) {
        public static TrainerDetailsResponse of(TrainerService.TrainerDetails d) {
            Trainer t = d.trainer();
            return new TrainerDetailsResponse(t.id(), t.slug(), t.title(), t.description(), t.position(),
                    TrainerProgressResponse.of(d.progress()),
                    d.tasks().stream().map(TaskListItemResponse::of).toList());
        }
    }

    /** Вариант ответа БЕЗ поля is_correct — иначе клиент увидит правильные ответы. */
    public record TaskOptionResponse(long id, String label, int position) {
        public static TaskOptionResponse of(TaskOption o) {
            return new TaskOptionResponse(o.id(), o.label(), o.position());
        }
    }

    public record TaskDetailsResponse(long id, long trainerId, TaskType type,
                                      String title, String statement, int points, int position,
                                      List<TaskOptionResponse> options,
                                      List<String> expectedMarkers,
                                      BigDecimal bugPenalty,
                                      boolean hasAutoGrading) {
        public static TaskDetailsResponse of(Task t, List<TaskOption> options) {
            // expectedMarkers НЕ скрываем — пользователь должен знать список маркеров для BUG_HUNT.
            // expectedOpenAnswer для OPEN, естественно, не отдаём — только флаг hasAutoGrading.
            return new TaskDetailsResponse(
                    t.id(), t.trainerId(), t.type(), t.title(), t.statement(),
                    t.points(), t.position(),
                    options == null ? List.of() : options.stream().map(TaskOptionResponse::of).toList(),
                    t.type() == TaskType.BUG_HUNT ? t.expectedMarkers() : null,
                    t.type() == TaskType.BUG_HUNT ? t.bugPenalty() : null,
                    autoGradingFor(t)
            );
        }

        private static boolean autoGradingFor(Task t) {
            return switch (t.type()) {
                case TEST, BUG_HUNT -> true;
                case OPEN -> t.expectedOpenAnswer() != null && !t.expectedOpenAnswer().isBlank();
            };
        }
    }

    public record AttemptResponse(long id, long taskId, AttemptStatus status, int score,
                                  String feedback, Instant createdAt, Instant evaluatedAt) {
        public static AttemptResponse of(Attempt a) {
            return new AttemptResponse(a.id(), a.taskId(), a.status(), a.score(),
                    a.feedback(), a.createdAt(), a.evaluatedAt());
        }
    }

    public record SubmitAttemptResponse(AttemptResponse attempt,
                                        int previousBestScore, int newBestScore, int totalScoreDelta) {
        public static SubmitAttemptResponse of(AttemptService.SubmitResult r) {
            return new SubmitAttemptResponse(
                    AttemptResponse.of(r.attempt()),
                    r.previousBestScore(), r.newBestScore(), r.totalScoreDelta()
            );
        }
    }

    public record DashboardTrainerItem(long id, String slug, String title,
                                       TrainerProgressResponse progress) {
        public static DashboardTrainerItem of(ProgressService.TrainerProgressItem i) {
            return new DashboardTrainerItem(i.trainer().id(), i.trainer().slug(), i.trainer().title(),
                    TrainerProgressResponse.of(i.progress()));
        }
    }

    public record DashboardResponse(UserResponse user, List<DashboardTrainerItem> trainers) {
        public static DashboardResponse of(ProgressService.Dashboard d) {
            return new DashboardResponse(
                    UserResponse.of(d.user()),
                    d.trainers().stream().map(DashboardTrainerItem::of).toList()
            );
        }
    }

    public record LeaderboardEntryResponse(long userId, String username, int totalScore, int rank) {
        public static LeaderboardEntryResponse of(UserRepository.LeaderboardEntry e, int rank) {
            return new LeaderboardEntryResponse(e.userId(), e.username(), e.totalScore(), rank);
        }
    }
}
