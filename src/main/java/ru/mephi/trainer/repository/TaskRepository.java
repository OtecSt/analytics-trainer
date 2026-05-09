package ru.mephi.trainer.repository;

import org.jdbi.v3.core.Handle;
import ru.mephi.trainer.domain.Task;
import ru.mephi.trainer.domain.TaskOption;

import java.util.List;
import java.util.Optional;

public class TaskRepository {

    public List<Task> findByTrainer(Handle h, long trainerId) {
        return h.createQuery("""
                SELECT * FROM tasks
                 WHERE trainer_id = :tid
                 ORDER BY position, id
                """)
                .bind("tid", trainerId)
                .map(RowMappers.task())
                .list();
    }

    public Optional<Task> findById(Handle h, long id) {
        return h.createQuery("SELECT * FROM tasks WHERE id = :id")
                .bind("id", id)
                .map(RowMappers.task())
                .findOne();
    }

    public List<TaskOption> findOptions(Handle h, long taskId) {
        return h.createQuery("""
                SELECT * FROM task_options
                 WHERE task_id = :tid
                 ORDER BY position, id
                """)
                .bind("tid", taskId)
                .map(RowMappers.taskOption())
                .list();
    }

    public int countByTrainer(Handle h, long trainerId) {
        return h.createQuery("SELECT COUNT(*) FROM tasks WHERE trainer_id = :tid")
                .bind("tid", trainerId)
                .mapTo(Integer.class)
                .one();
    }
}
