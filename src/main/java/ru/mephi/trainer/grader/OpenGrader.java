package ru.mephi.trainer.grader;

import ru.mephi.trainer.domain.AttemptStatus;
import ru.mephi.trainer.domain.Task;
import ru.mephi.trainer.domain.TaskOption;
import ru.mephi.trainer.domain.TaskType;
import ru.mephi.trainer.exception.ApiException;

import java.text.Normalizer;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Автопроверка для OPEN: нормализуем регистр, диакритику, знаки препинания,
 * сжимаем пробелы и сравниваем с эталоном.
 *
 * Если у задания нет expected_open_answer — попытка уходит в PENDING_REVIEW
 * с нулевым счётом до ручной проверки.
 */
public class OpenGrader implements Grader {

    private static final Pattern NON_LETTERS = Pattern.compile("[^\\p{L}\\p{N}\\s]");
    private static final Pattern WHITESPACES = Pattern.compile("\\s+");

    @Override public TaskType type() { return TaskType.OPEN; }

    @Override
    public GradeResult grade(Task task, List<TaskOption> options, AnswerPayload answer) {
        if (!(answer instanceof AnswerPayload.Open o)) {
            throw new ApiException(400, "Ожидается ответ типа OPEN: { text: \"...\" }");
        }
        if (o.text() == null || o.text().isBlank()) {
            throw new ApiException(400, "Поле text обязательно и не должно быть пустым");
        }

        if (task.expectedOpenAnswer() == null || task.expectedOpenAnswer().isBlank()) {
            return new GradeResult(AttemptStatus.PENDING_REVIEW, 0,
                    "Задание не имеет эталонного ответа — отправлено на ручную проверку.");
        }

        String got      = normalize(o.text());
        String expected = normalize(task.expectedOpenAnswer());

        if (got.equals(expected)) {
            return new GradeResult(AttemptStatus.CORRECT, task.points(),
                    "Ответ совпал с эталоном.");
        }
        return new GradeResult(AttemptStatus.INCORRECT, 0,
                "Ответ не совпал с эталоном по нормализованному сравнению.");
    }

    static String normalize(String s) {
        if (s == null) return "";
        String n = Normalizer.normalize(s, Normalizer.Form.NFKC).toLowerCase();
        n = NON_LETTERS.matcher(n).replaceAll(" ");
        n = WHITESPACES.matcher(n).replaceAll(" ").trim();
        return n;
    }
}
