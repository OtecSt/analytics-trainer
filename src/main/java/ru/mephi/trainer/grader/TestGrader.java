package ru.mephi.trainer.grader;

import ru.mephi.trainer.domain.AttemptStatus;
import ru.mephi.trainer.domain.Task;
import ru.mephi.trainer.domain.TaskOption;
import ru.mephi.trainer.domain.TaskType;
import ru.mephi.trainer.exception.ApiException;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Полный балл — если множество выбранных option_id точно совпадает с множеством
 * правильных. В противном случае 0 баллов (без частичного кредита, чтобы не
 * поощрять «выбрал всё подряд»).
 */
public class TestGrader implements Grader {

    @Override public TaskType type() { return TaskType.TEST; }

    @Override
    public GradeResult grade(Task task, List<TaskOption> options, AnswerPayload answer) {
        if (!(answer instanceof AnswerPayload.Test t)) {
            throw new ApiException(400, "Ожидается ответ типа TEST: { selectedOptionIds: [...] }");
        }
        if (t.selectedOptionIds() == null) {
            throw new ApiException(400, "selectedOptionIds обязателен (массив id, может быть пустым)");
        }

        Set<Long> validIds = options.stream().map(TaskOption::id).collect(Collectors.toSet());
        for (Long id : t.selectedOptionIds()) {
            if (id == null || !validIds.contains(id)) {
                throw new ApiException(400, "selectedOptionIds содержит id, не относящийся к этому заданию: " + id);
            }
        }

        Set<Long> correct  = options.stream().filter(TaskOption::isCorrect).map(TaskOption::id).collect(Collectors.toSet());
        Set<Long> selected = new HashSet<>(t.selectedOptionIds());

        if (selected.equals(correct)) {
            return new GradeResult(AttemptStatus.CORRECT, task.points(),
                    "Все варианты выбраны верно.");
        }
        return new GradeResult(AttemptStatus.INCORRECT, 0,
                "Ожидался другой набор вариантов. Правильных вариантов: " + correct.size() + ".");
    }
}
