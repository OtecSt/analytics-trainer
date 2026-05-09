package ru.mephi.trainer.domain;

import java.math.BigDecimal;
import java.util.List;

public record Task(
        long id,
        long trainerId,
        TaskType type,
        String title,
        String statement,
        int points,
        int position,
        String expectedOpenAnswer,   // null для TEST/BUG_HUNT и для OPEN без автопроверки
        List<String> expectedMarkers, // только для BUG_HUNT
        BigDecimal bugPenalty
) {}
