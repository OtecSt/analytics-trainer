package ru.mephi.trainer.grader;

import ru.mephi.trainer.domain.TaskType;
import ru.mephi.trainer.exception.ApiException;

import java.util.EnumMap;
import java.util.Map;

public class GraderRegistry {

    private final Map<TaskType, Grader> graders = new EnumMap<>(TaskType.class);

    public GraderRegistry register(Grader g) {
        graders.put(g.type(), g);
        return this;
    }

    public Grader forType(TaskType type) {
        Grader g = graders.get(type);
        if (g == null) throw new ApiException(500, "no grader registered for type " + type);
        return g;
    }
}
