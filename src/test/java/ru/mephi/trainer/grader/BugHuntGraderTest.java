package ru.mephi.trainer.grader;

import org.junit.jupiter.api.Test;
import ru.mephi.trainer.domain.AttemptStatus;
import ru.mephi.trainer.domain.Task;
import ru.mephi.trainer.domain.TaskType;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BugHuntGraderTest {

    private final BugHuntGrader grader = new BugHuntGrader();

    private Task task(int points, double penalty, String... markers) {
        return new Task(1, 1, TaskType.BUG_HUNT, "t", "s", points, 1, null,
                List.of(markers), BigDecimal.valueOf(penalty));
    }

    @Test
    void all_markers_full_score() {
        var t = task(20, 0.25, "a", "b", "c");
        var r = grader.grade(t, List.of(), new AnswerPayload.BugHunt(List.of("a", "b", "c")));
        assertEquals(AttemptStatus.CORRECT, r.status());
        assertEquals(20, r.score());
    }

    @Test
    void partial_credit_one_of_three() {
        var t = task(15, 0.25, "a", "b", "c");
        var r = grader.grade(t, List.of(), new AnswerPayload.BugHunt(List.of("a")));
        // 1/3 * 15 = 5
        assertEquals(AttemptStatus.PARTIAL, r.status());
        assertEquals(5, r.score());
    }

    @Test
    void false_positive_reduces_score() {
        var t = task(20, 0.25, "a", "b", "c", "d");
        // 2 верных + 1 ложный: rawHits = 0.5; penalty = 0.25; raw = 0.25; score = 5
        var r = grader.grade(t, List.of(), new AnswerPayload.BugHunt(List.of("a", "b", "wrong")));
        assertTrue(r.score() > 0 && r.score() < 20, "expected partial, got " + r.score());
        assertEquals(AttemptStatus.PARTIAL, r.status());
    }

    @Test
    void only_wrong_markers_zero_score() {
        var t = task(10, 0.5, "a", "b");
        var r = grader.grade(t, List.of(), new AnswerPayload.BugHunt(List.of("x", "y", "z")));
        assertEquals(AttemptStatus.INCORRECT, r.status());
        assertEquals(0, r.score());
    }

    @Test
    void empty_answer_zero_score() {
        var t = task(10, 0.25, "a", "b");
        var r = grader.grade(t, List.of(), new AnswerPayload.BugHunt(List.of()));
        assertEquals(0, r.score());
        assertEquals(AttemptStatus.INCORRECT, r.status());
    }

    @Test
    void duplicates_do_not_inflate_score() {
        var t = task(10, 0.25, "a", "b");
        var r = grader.grade(t, List.of(), new AnswerPayload.BugHunt(List.of("a", "a", "a")));
        // 1/2 * 10 = 5, дубли не увеличивают
        assertEquals(5, r.score());
    }
}
