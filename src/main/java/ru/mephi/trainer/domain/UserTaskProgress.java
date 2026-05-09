package ru.mephi.trainer.domain;

import java.time.Instant;

public record UserTaskProgress(
        long userId,
        long taskId,
        int bestScore,
        Long bestAttemptId,
        int attemptsCount,
        Instant updatedAt
) {}
