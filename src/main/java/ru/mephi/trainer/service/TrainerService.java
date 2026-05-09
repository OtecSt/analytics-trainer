package ru.mephi.trainer.service;

import org.jdbi.v3.core.Jdbi;
import ru.mephi.trainer.domain.Task;
import ru.mephi.trainer.domain.Trainer;
import ru.mephi.trainer.exception.ApiException;
import ru.mephi.trainer.repository.ProgressRepository;
import ru.mephi.trainer.repository.TaskRepository;
import ru.mephi.trainer.repository.TrainerRepository;

import java.util.List;

public class TrainerService {

    private final Jdbi jdbi;
    private final TrainerRepository trainers;
    private final TaskRepository tasks;
    private final ProgressRepository progress;

    public TrainerService(Jdbi jdbi, TrainerRepository trainers, TaskRepository tasks, ProgressRepository progress) {
        this.jdbi = jdbi;
        this.trainers = trainers;
        this.tasks = tasks;
        this.progress = progress;
    }

    public List<TrainerWithProgress> listForUser(long userId) {
        return jdbi.withHandle(h ->
                trainers.findAll(h).stream()
                        .map(t -> new TrainerWithProgress(t, progress.trainerProgress(h, userId, t.id())))
                        .toList()
        );
    }

    public TrainerDetails getForUser(long userId, long trainerId) {
        return jdbi.withHandle(h -> {
            Trainer t = trainers.findById(h, trainerId)
                    .orElseThrow(() -> new ApiException(404, "trainer not found"));
            List<Task> taskList = tasks.findByTrainer(h, trainerId);
            ProgressRepository.TrainerProgressRow tp = progress.trainerProgress(h, userId, trainerId);
            return new TrainerDetails(t, taskList, tp);
        });
    }

    public record TrainerWithProgress(Trainer trainer, ProgressRepository.TrainerProgressRow progress) {}
    public record TrainerDetails(Trainer trainer, List<Task> tasks, ProgressRepository.TrainerProgressRow progress) {}
}
