package ru.mephi.trainer.grader;

import ru.mephi.trainer.domain.AttemptStatus;
import ru.mephi.trainer.domain.Task;
import ru.mephi.trainer.domain.TaskOption;
import ru.mephi.trainer.domain.TaskType;
import ru.mephi.trainer.exception.ApiException;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Частичный кредит:
 *   raw = truePositives / |expected|  -  falsePositives * bug_penalty
 *   raw clamped to [0, 1]
 *   score = round(raw * task.points)
 *
 * Это поощряет точность: «выбери всё подряд» обнуляет результат за счёт штрафа.
 */
public class BugHuntGrader implements Grader {

    @Override public TaskType type() { return TaskType.BUG_HUNT; }

    @Override
    public GradeResult grade(Task task, List<TaskOption> options, AnswerPayload answer) {
        if (!(answer instanceof AnswerPayload.BugHunt b)) {
            throw new ApiException(400, "Ожидается ответ типа BUG_HUNT: { foundMarkers: [...] }");
        }
        List<String> expectedList = task.expectedMarkers();
        if (expectedList == null || expectedList.isEmpty()) {
            throw new ApiException(500, "BUG_HUNT задание " + task.id() + " не имеет expected_markers");
        }
        if (b.foundMarkers() == null) {
            throw new ApiException(400, "foundMarkers обязателен (массив строк, может быть пустым)");
        }

        Set<String> expected = new HashSet<>(expectedList);
        Set<String> found    = new HashSet<>(b.foundMarkers());

        Set<String> truePos = new HashSet<>(found);
        truePos.retainAll(expected);

        Set<String> falsePos = new HashSet<>(found);
        falsePos.removeAll(expected);

        double rawHits  = (double) truePos.size() / expected.size();
        double penalty  = falsePos.size() * task.bugPenalty().doubleValue();
        double rawScore = Math.max(0.0, Math.min(1.0, rawHits - penalty));
        int score = (int) Math.round(rawScore * task.points());

        AttemptStatus status;
        if (score >= task.points()) status = AttemptStatus.CORRECT;
        else if (score > 0)         status = AttemptStatus.PARTIAL;
        else                        status = AttemptStatus.INCORRECT;

        String fb = "Найдено правильных: " + truePos.size() + "/" + expected.size()
                + ", лишних: " + falsePos.size()
                + ", балл: " + score + "/" + task.points();
        return new GradeResult(status, score, fb);
    }
}
