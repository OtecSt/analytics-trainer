package ru.mephi.trainer.grader;

import ru.mephi.trainer.domain.Task;
import ru.mephi.trainer.domain.TaskOption;
import ru.mephi.trainer.domain.TaskType;

import java.util.List;

public interface Grader {
    TaskType type();
    GradeResult grade(Task task, List<TaskOption> options, AnswerPayload answer);
}
