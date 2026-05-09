package ru.mephi.trainer.web.controller;

import io.javalin.http.Context;
import ru.mephi.trainer.exception.ApiException;
import ru.mephi.trainer.service.LeaderboardService;
import ru.mephi.trainer.web.dto.Dtos.LeaderboardEntryResponse;

import java.util.ArrayList;
import java.util.List;

public class LeaderboardController {

    private final LeaderboardService leaderboard;

    public LeaderboardController(LeaderboardService leaderboard) { this.leaderboard = leaderboard; }

    public void top(Context ctx) {
        int limit;
        try { limit = Integer.parseInt(ctx.queryParamAsClass("limit", String.class).getOrDefault("20")); }
        catch (Exception e) { throw new ApiException(400, "invalid limit"); }

        var rows = leaderboard.top(limit);
        List<LeaderboardEntryResponse> out = new ArrayList<>(rows.size());
        for (int i = 0; i < rows.size(); i++) {
            out.add(LeaderboardEntryResponse.of(rows.get(i), i + 1));
        }
        ctx.json(out);
    }
}
