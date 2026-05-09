package ru.mephi.trainer.repository;

import org.jdbi.v3.core.Handle;
import ru.mephi.trainer.domain.Attempt;
import ru.mephi.trainer.domain.AttemptStatus;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public class AttemptRepository {

    public long create(Handle h, long userId, long taskId,
                       AttemptStatus status, int score,
                       String payloadJson, String feedback, Instant evaluatedAt) {
        return h.createUpdate("""
                INSERT INTO attempts(user_id, task_id, status, score, payload, feedback, evaluated_at)
                VALUES (:u, :t, :s, :sc, CAST(:p AS JSONB), :f, :e)
                RETURNING id
                """)
                .bind("u", userId)
                .bind("t", taskId)
                .bind("s", status.name())
                .bind("sc", score)
                .bind("p", payloadJson)
                .bind("f", feedback)
                .bind("e", evaluatedAt)
                .executeAndReturnGeneratedKeys("id")
                .mapTo(Long.class)
                .one();
    }

    public Optional<Attempt> findById(Handle h, long id) {
        return h.createQuery("SELECT * FROM attempts WHERE id = :id")
                .bind("id", id)
                .map(RowMappers.attempt())
                .findOne();
    }

    public List<Attempt> findByUser(Handle h, long userId, int limit) {
        return h.createQuery("""
                SELECT * FROM attempts
                 WHERE user_id = :u
                 ORDER BY created_at DESC, id DESC
                 LIMIT :lim
                """)
                .bind("u", userId)
                .bind("lim", limit)
                .map(RowMappers.attempt())
                .list();
    }

    public List<Attempt> findByUserAndTask(Handle h, long userId, long taskId) {
        return h.createQuery("""
                SELECT * FROM attempts
                 WHERE user_id = :u AND task_id = :t
                 ORDER BY score DESC, created_at DESC
                """)
                .bind("u", userId)
                .bind("t", taskId)
                .map(RowMappers.attempt())
                .list();
    }
}
