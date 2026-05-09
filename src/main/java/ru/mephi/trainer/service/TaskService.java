package ru.mephi.trainer.service;

import org.jdbi.v3.core.Jdbi;
import ru.mephi.trainer.domain.Task;
import ru.mephi.trainer.domain.TaskOption;
import ru.mephi.trainer.exception.ApiException;
import ru.mephi.trainer.repository.TaskRepository;

import java.util.List;

public class TaskService {

    private final Jdbi jdbi;
    private final TaskRepository tasks;

    public TaskService(Jdbi jdbi, TaskRepository tasks) {
        this.jdbi = jdbi;
        this.tasks = tasks;
    }

    public TaskWithOptions get(long id) {
        return jdbi.withHandle(h -> {
            Task t = tasks.findById(h, id)
                    .orElseThrow(() -> new ApiException(404, "task not found"));
            List<TaskOption> opts = tasks.findOptions(h, id);
            return new TaskWithOptions(t, opts);
        });
    }

    public record TaskWithOptions(Task task, List<TaskOption> options) {}
}
