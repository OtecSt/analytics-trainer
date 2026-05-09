package ru.mephi.trainer.domain;

import java.time.Instant;

public record Trainer(
        long id,
        String slug,
        String title,
        String description,
        int position,
        Instant createdAt
) {}
