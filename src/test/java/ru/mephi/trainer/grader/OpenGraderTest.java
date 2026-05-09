package ru.mephi.trainer.grader;

import org.junit.jupiter.api.Test;
import ru.mephi.trainer.domain.AttemptStatus;
import ru.mephi.trainer.domain.Task;
import ru.mephi.trainer.domain.TaskType;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class OpenGraderTest {

    private final OpenGrader grader = new OpenGrader();

    private Task openWithExpected(String expected) {
        return new Task(1, 1, TaskType.OPEN, "t", "s", 10, 1, expected, null, BigDecimal.ZERO);
    }

    @Test
    void exact_match_full_score() {
        var t = openWithExpected("hello world");
        var r = grader.grade(t, List.of(), new AnswerPayload.Open("hello world"));
        assertEquals(AttemptStatus.CORRECT, r.status());
        assertEquals(10, r.score());
    }

    @Test
    void normalises_case_and_whitespace() {
        var t = openWithExpected("Hello World");
        var r = grader.grade(t, List.of(), new AnswerPayload.Open("  HELLO   world  "));
        assertEquals(AttemptStatus.CORRECT, r.status());
    }

    @Test
    void normalises_punctuation() {
        var t = openWithExpected("a, b, c");
        var r = grader.grade(t, List.of(), new AnswerPayload.Open("a; b! c?"));
        assertEquals(AttemptStatus.CORRECT, r.status());
    }

    @Test
    void without_expected_pending_review() {
        var t = new Task(1, 1, TaskType.OPEN, "t", "s", 10, 1, null, null, BigDecimal.ZERO);
        var r = grader.grade(t, List.of(), new AnswerPayload.Open("любой ответ"));
        assertEquals(AttemptStatus.PENDING_REVIEW, r.status());
        assertEquals(0, r.score());
    }

    @Test
    void mismatch_is_incorrect() {
        var t = openWithExpected("foo");
        var r = grader.grade(t, List.of(), new AnswerPayload.Open("bar"));
        assertEquals(AttemptStatus.INCORRECT, r.status());
        assertEquals(0, r.score());
    }
}
