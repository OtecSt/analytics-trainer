package ru.mephi.trainer.service;

import org.jdbi.v3.core.Jdbi;
import ru.mephi.trainer.domain.Trainer;
import ru.mephi.trainer.domain.User;
import ru.mephi.trainer.domain.UserTaskProgress;
import ru.mephi.trainer.exception.ApiException;
import ru.mephi.trainer.repository.ProgressRepository;
import ru.mephi.trainer.repository.TrainerRepository;
import ru.mephi.trainer.repository.UserRepository;

import java.util.List;

public class ProgressService {

    private final Jdbi jdbi;
    private final UserRepository users;
    private final TrainerRepository trainers;
    private final ProgressRepository progress;

    public ProgressService(Jdbi jdbi, UserRepository users,
                           TrainerRepository trainers, ProgressRepository progress) {
        this.jdbi = jdbi;
        this.users = users;
        this.trainers = trainers;
        this.progress = progress;
    }

    public Dashboard dashboard(long userId) {
        return jdbi.withHandle(h -> {
            User u = users.findById(h, userId)
                    .orElseThrow(() -> new ApiException(404, "user not found"));
            List<TrainerProgressItem> rows = trainers.findAll(h).stream()
                    .map(t -> {
                        var tp = progress.trainerProgress(h, userId, t.id());
                        return new TrainerProgressItem(t, tp);
                    })
                    .toList();
            return new Dashboard(u, rows);
        });
    }

    public List<UserTaskProgress> listMyTaskProgress(long userId) {
        return jdbi.withHandle(h -> progress.findByUser(h, userId));
    }

    public record TrainerProgressItem(Trainer trainer, ProgressRepository.TrainerProgressRow progress) {}
    public record Dashboard(User user, List<TrainerProgressItem> trainers) {}
}
