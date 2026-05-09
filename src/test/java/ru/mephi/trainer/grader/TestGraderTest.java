package ru.mephi.trainer.grader;

import org.junit.jupiter.api.Test;
import ru.mephi.trainer.domain.AttemptStatus;
import ru.mephi.trainer.domain.Task;
import ru.mephi.trainer.domain.TaskOption;
import ru.mephi.trainer.domain.TaskType;
import ru.mephi.trainer.exception.ApiException;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TestGraderTest {

    private final TestGrader grader = new TestGrader();

    private Task task() {
        return new Task(1, 1, TaskType.TEST, "t", "s", 10, 1, null, null, BigDecimal.ZERO);
    }

    private List<TaskOption> options() {
        return List.of(
                new TaskOption(1, 1, "A", false, 1),
                new TaskOption(2, 1, "B", true,  2),
                new TaskOption(3, 1, "C", true,  3),
                new TaskOption(4, 1, "D", false, 4)
        );
    }

    @Test
    void exact_match_full_score() {
        var r = grader.grade(task(), options(), new AnswerPayload.Test(List.of(2L, 3L)));
        assertEquals(AttemptStatus.CORRECT, r.status());
        assertEquals(10, r.score());
    }

    @Test
    void partial_selection_zero_score() {
        var r = grader.grade(task(), options(), new AnswerPayload.Test(List.of(2L)));
        assertEquals(AttemptStatus.INCORRECT, r.status());
        assertEquals(0, r.score());
    }

    @Test
    void extra_wrong_option_zero_score() {
        var r = grader.grade(task(), options(), new AnswerPayload.Test(List.of(1L, 2L, 3L)));
        assertEquals(AttemptStatus.INCORRECT, r.status());
        assertEquals(0, r.score());
    }

    @Test
    void empty_selection_zero_score() {
        var r = grader.grade(task(), options(), new AnswerPayload.Test(List.of()));
        assertEquals(AttemptStatus.INCORRECT, r.status());
        assertEquals(0, r.score());
    }

    @Test
    void rejects_id_not_in_options() {
        ApiException ex = assertThrows(ApiException.class, () ->
                grader.grade(task(), options(), new AnswerPayload.Test(List.of(99L))));
        assertEquals(400, ex.statusCode());
    }

    @Test
    void rejects_wrong_payload_type() {
        ApiException ex = assertThrows(ApiException.class, () ->
                grader.grade(task(), options(), new AnswerPayload.Open("text")));
        assertEquals(400, ex.statusCode());
    }
}
