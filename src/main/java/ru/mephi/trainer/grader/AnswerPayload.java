package ru.mephi.trainer.grader;

import java.util.List;

/**
 * Sealed-иерархия payload-ов для разных типов заданий.
 * Парсится из JSONB request-body с валидацией формы по типу Task.
 */
public sealed interface AnswerPayload {

    record Test(List<Long> selectedOptionIds) implements AnswerPayload {}

    record BugHunt(List<String> foundMarkers) implements AnswerPayload {}

    record Open(String text) implements AnswerPayload {}
}
