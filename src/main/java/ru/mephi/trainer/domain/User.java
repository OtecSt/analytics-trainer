package ru.mephi.trainer.domain;

import java.time.Instant;

public record User(
        long id,
        String username,
        String passwordHash,
        Role role,
        int totalScore,
        Instant createdAt
) {}
