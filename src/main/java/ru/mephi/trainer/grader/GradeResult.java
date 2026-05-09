package ru.mephi.trainer.grader;

import ru.mephi.trainer.domain.AttemptStatus;

public record GradeResult(
        AttemptStatus status,
        int score,
        String feedback
) {}
