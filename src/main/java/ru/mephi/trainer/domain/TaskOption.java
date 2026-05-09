package ru.mephi.trainer.domain;

public record TaskOption(
        long id,
        long taskId,
        String label,
        boolean isCorrect,
        int position
) {}
