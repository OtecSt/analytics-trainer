package ru.mephi.trainer.repository;

import org.jdbi.v3.core.mapper.RowMapper;
import ru.mephi.trainer.domain.*;

import java.math.BigDecimal;
import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;

public final class RowMappers {

    private RowMappers() {}

    public static RowMapper<User> user() {
        return (rs, ctx) -> new User(
                rs.getLong("id"),
                rs.getString("username"),
                rs.getString("password_hash"),
                Role.valueOf(rs.getString("role")),
                rs.getInt("total_score"),
                rs.getTimestamp("created_at").toInstant()
        );
    }

    public static RowMapper<Trainer> trainer() {
        return (rs, ctx) -> new Trainer(
                rs.getLong("id"),
                rs.getString("slug"),
                rs.getString("title"),
                rs.getString("description"),
                rs.getInt("position"),
                rs.getTimestamp("created_at").toInstant()
        );
    }

    public static RowMapper<Task> task() {
        return (rs, ctx) -> new Task(
                rs.getLong("id"),
                rs.getLong("trainer_id"),
                TaskType.valueOf(rs.getString("type")),
                rs.getString("title"),
                rs.getString("statement"),
                rs.getInt("points"),
                rs.getInt("position"),
                rs.getString("expected_open_answer"),
                stringArray(rs, "expected_markers"),
                rs.getBigDecimal("bug_penalty") == null ? BigDecimal.ZERO : rs.getBigDecimal("bug_penalty")
        );
    }

    public static RowMapper<TaskOption> taskOption() {
        return (rs, ctx) -> new TaskOption(
                rs.getLong("id"),
                rs.getLong("task_id"),
                rs.getString("label"),
                rs.getBoolean("is_correct"),
                rs.getInt("position")
        );
    }

    public static RowMapper<Attempt> attempt() {
        return (rs, ctx) -> new Attempt(
                rs.getLong("id"),
                rs.getLong("user_id"),
                rs.getLong("task_id"),
                AttemptStatus.valueOf(rs.getString("status")),
                rs.getInt("score"),
                rs.getString("payload"),
                rs.getString("feedback"),
                rs.getTimestamp("created_at").toInstant(),
                instantOrNull(rs, "evaluated_at")
        );
    }

    public static RowMapper<UserTaskProgress> userTaskProgress() {
        return (rs, ctx) -> new UserTaskProgress(
                rs.getLong("user_id"),
                rs.getLong("task_id"),
                rs.getInt("best_score"),
                (Long) rs.getObject("best_attempt_id"),
                rs.getInt("attempts_count"),
                rs.getTimestamp("updated_at").toInstant()
        );
    }

    private static Instant instantOrNull(ResultSet rs, String column) throws SQLException {
        var ts = rs.getTimestamp(column);
        return ts == null ? null : ts.toInstant();
    }

    private static List<String> stringArray(ResultSet rs, String column) throws SQLException {
        Array arr = rs.getArray(column);
        if (arr == null) return List.of();
        Object raw = arr.getArray();
        if (raw instanceof String[] s) return Arrays.asList(s);
        if (raw instanceof Object[] o) {
            String[] out = new String[o.length];
            for (int i = 0; i < o.length; i++) out[i] = String.valueOf(o[i]);
            return Arrays.asList(out);
        }
        throw new SQLException("Unexpected array element type for column " + column);
    }
}
