package ru.mephi.trainer.it;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import ru.mephi.trainer.domain.Task;
import ru.mephi.trainer.domain.TaskOption;
import ru.mephi.trainer.domain.TaskType;

import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class LeaderboardIT extends BaseIntegrationTest {

    private Task firstTest() {
        return jdbi.withHandle(h -> h.createQuery(
                "SELECT * FROM tasks WHERE type='TEST' ORDER BY id LIMIT 1")
                .map(ru.mephi.trainer.repository.RowMappers.task())
                .one());
    }

    private List<Long> correctIds(long taskId) {
        return jdbi.withHandle(h -> taskRepo.findOptions(h, taskId).stream()
                .filter(TaskOption::isCorrect).map(TaskOption::id).collect(Collectors.toList()));
    }

    private JsonNode testAnswer(List<Long> ids) {
        ObjectNode root = mapper.createObjectNode();
        ArrayNode arr = root.putArray("selectedOptionIds");
        ids.forEach(arr::add);
        return root;
    }

    @Test
    void leaderboard_orders_users_by_total_score_desc() {
        long alice = authService.register("alice", "secret123").user().id();
        long bob   = authService.register("bob",   "secret123").user().id();
        long carol = authService.register("carol", "secret123").user().id();

        Task t = firstTest();
        var correct = correctIds(t.id());
        var wrong = List.<Long>of();

        attemptService.submit(alice, t.id(), testAnswer(correct));
        attemptService.submit(bob,   t.id(), testAnswer(wrong));
        // carol — без попыток

        var top = leaderboardService.top(10);
        assertEquals(3, top.size());
        assertEquals("alice", top.get(0).username());
        assertEquals(t.points(), top.get(0).totalScore());
        assertTrue(top.get(1).totalScore() == 0 || top.get(0).totalScore() >= top.get(1).totalScore());
    }

    @Test
    void leaderboard_excludes_admins() {
        authService.ensureAdmin("admin", "admin123");
        authService.register("user1", "secret123");

        var top = leaderboardService.top(10);
        assertTrue(top.stream().noneMatch(e -> "admin".equals(e.username())));
    }
}
