package ru.mephi.trainer.repository;

import org.jdbi.v3.core.Handle;
import ru.mephi.trainer.domain.UserTaskProgress;

import java.util.List;
import java.util.Optional;

public class ProgressRepository {

    /** Возвращает старый best_score (или 0, если строки ещё не было). */
    public int currentBestScore(Handle h, long userId, long taskId) {
        return h.createQuery("""
                SELECT COALESCE(best_score, 0) AS s
                  FROM user_task_progress
                 WHERE user_id = :u AND task_id = :t
                """)
                .bind("u", userId)
                .bind("t", taskId)
                .mapTo(Integer.class)
                .findOne()
                .orElse(0);
    }

    /**
     * UPSERT: ставит best_score = MAX(старый, новый), привязывает best_attempt_id,
     * инкрементит attempts_count.
     */
    public void upsert(Handle h, long userId, long taskId, int newScore, long attemptId) {
        h.createUpdate("""
                INSERT INTO user_task_progress(user_id, task_id, best_score, best_attempt_id, attempts_count, updated_at)
                VALUES (:u, :t, :s, :a, 1, now())
                ON CONFLICT (user_id, task_id) DO UPDATE
                  SET best_score      = GREATEST(user_task_progress.best_score, EXCLUDED.best_score),
                      best_attempt_id = CASE
                                          WHEN EXCLUDED.best_score > user_task_progress.best_score THEN EXCLUDED.best_attempt_id
                                          ELSE user_task_progress.best_attempt_id
                                        END,
                      attempts_count  = user_task_progress.attempts_count + 1,
                      updated_at      = now()
                """)
                .bind("u", userId)
                .bind("t", taskId)
                .bind("s", newScore)
                .bind("a", attemptId)
                .execute();
    }

    public Optional<UserTaskProgress> find(Handle h, long userId, long taskId) {
        return h.createQuery("""
                SELECT * FROM user_task_progress
                 WHERE user_id = :u AND task_id = :t
                """)
                .bind("u", userId)
                .bind("t", taskId)
                .map(RowMappers.userTaskProgress())
                .findOne();
    }

    public List<UserTaskProgress> findByUser(Handle h, long userId) {
        return h.createQuery("""
                SELECT * FROM user_task_progress
                 WHERE user_id = :u
                 ORDER BY task_id
                """)
                .bind("u", userId)
                .map(RowMappers.userTaskProgress())
                .list();
    }

    public TrainerProgressRow trainerProgress(Handle h, long userId, long trainerId) {
        return h.createQuery("""
                SELECT
                  (SELECT COUNT(*) FROM tasks WHERE trainer_id = :tid)             AS total_tasks,
                  (SELECT COUNT(*) FROM tasks t
                     LEFT JOIN user_task_progress p ON p.task_id = t.id AND p.user_id = :u
                    WHERE t.trainer_id = :tid AND p.best_score > 0)                AS solved_tasks,
                  (SELECT COALESCE(SUM(p.best_score), 0)
                     FROM user_task_progress p
                     JOIN tasks t ON t.id = p.task_id
                    WHERE t.trainer_id = :tid AND p.user_id = :u)                  AS earned_score,
                  (SELECT COALESCE(SUM(points), 0)
                     FROM tasks WHERE trainer_id = :tid)                           AS max_score
                """)
                .bind("u", userId)
                .bind("tid", trainerId)
                .map((rs, ctx) -> new TrainerProgressRow(
                        rs.getInt("total_tasks"),
                        rs.getInt("solved_tasks"),
                        rs.getInt("earned_score"),
                        rs.getInt("max_score")
                ))
                .one();
    }

    public record TrainerProgressRow(int totalTasks, int solvedTasks, int earnedScore, int maxScore) {}
}
