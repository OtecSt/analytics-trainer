package ru.mephi.trainer.service;

import org.jdbi.v3.core.Jdbi;
import ru.mephi.trainer.repository.UserRepository;

import java.util.List;

public class LeaderboardService {

    private final Jdbi jdbi;
    private final UserRepository users;

    public LeaderboardService(Jdbi jdbi, UserRepository users) {
        this.jdbi = jdbi;
        this.users = users;
    }

    public List<UserRepository.LeaderboardEntry> top(int limit) {
        int safeLimit = Math.max(1, Math.min(100, limit));
        return jdbi.withHandle(h -> users.leaderboard(h, safeLimit));
    }
}
