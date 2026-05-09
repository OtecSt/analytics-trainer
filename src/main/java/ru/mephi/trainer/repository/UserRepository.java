package ru.mephi.trainer.repository;

import org.jdbi.v3.core.Handle;
import ru.mephi.trainer.domain.Role;
import ru.mephi.trainer.domain.User;

import java.util.List;
import java.util.Optional;

public class UserRepository {

    public Optional<User> findByUsername(Handle h, String username) {
        return h.createQuery("SELECT * FROM users WHERE username = :u")
                .bind("u", username)
                .map(RowMappers.user())
                .findOne();
    }

    public Optional<User> findById(Handle h, long id) {
        return h.createQuery("SELECT * FROM users WHERE id = :id")
                .bind("id", id)
                .map(RowMappers.user())
                .findOne();
    }

    public boolean existsByUsername(Handle h, String username) {
        return h.createQuery("SELECT 1 FROM users WHERE username = :u")
                .bind("u", username)
                .mapTo(Integer.class)
                .findOne()
                .isPresent();
    }

    public long create(Handle h, String username, String passwordHash, Role role) {
        return h.createUpdate("""
                INSERT INTO users(username, password_hash, role)
                VALUES (:u, :p, :r)
                """)
                .bind("u", username)
                .bind("p", passwordHash)
                .bind("r", role.name())
                .executeAndReturnGeneratedKeys("id")
                .mapTo(Long.class)
                .one();
    }

    public int addToTotalScore(Handle h, long userId, int delta) {
        return h.createUpdate("UPDATE users SET total_score = total_score + :d WHERE id = :id")
                .bind("d", delta)
                .bind("id", userId)
                .execute();
    }

    public List<LeaderboardEntry> leaderboard(Handle h, int limit) {
        return h.createQuery("""
                SELECT id, username, total_score
                  FROM users
                 WHERE role = 'USER'
                 ORDER BY total_score DESC, username ASC
                 LIMIT :lim
                """)
                .bind("lim", limit)
                .map((rs, ctx) -> new LeaderboardEntry(
                        rs.getLong("id"),
                        rs.getString("username"),
                        rs.getInt("total_score")
                ))
                .list();
    }

    public record LeaderboardEntry(long userId, String username, int totalScore) {}
}
