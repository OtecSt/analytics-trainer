package ru.mephi.trainer.domain;

import java.time.Instant;

public record Attempt(
        long id,
        long userId,
        long taskId,
        AttemptStatus status,
        int score,
        String payloadJson,
        String feedback,
        Instant createdAt,
        Instant evaluatedAt
) {}
