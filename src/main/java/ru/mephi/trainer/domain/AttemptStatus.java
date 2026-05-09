package ru.mephi.trainer.domain;

public enum AttemptStatus {
    CORRECT,         // максимальный балл
    PARTIAL,         // частичный балл (BUG_HUNT)
    INCORRECT,       // 0 баллов
    PENDING_REVIEW   // OPEN без эталонного ответа: 0 баллов до ручной проверки
}
