package ru.mephi.trainer.web.controller;

import io.javalin.http.Context;
import ru.mephi.trainer.exception.ApiException;
import ru.mephi.trainer.security.AuthMiddleware;
import ru.mephi.trainer.service.AttemptService;
import ru.mephi.trainer.service.ProgressService;
import ru.mephi.trainer.web.dto.Dtos.AttemptResponse;
import ru.mephi.trainer.web.dto.Dtos.DashboardResponse;

public class MeController {

    private final ProgressService progress;
    private final AttemptService attempts;

    public MeController(ProgressService progress, AttemptService attempts) {
        this.progress = progress;
        this.attempts = attempts;
    }

    public void dashboard(Context ctx) {
        var p = AuthMiddleware.principal(ctx);
        ctx.json(DashboardResponse.of(progress.dashboard(p.userId())));
    }

    public void listAttempts(Context ctx) {
        var p = AuthMiddleware.principal(ctx);
        int limit;
        try { limit = Integer.parseInt(ctx.queryParamAsClass("limit", String.class).getOrDefault("50")); }
        catch (Exception e) { throw new ApiException(400, "invalid limit"); }
        if (limit < 1 || limit > 200) throw new ApiException(400, "limit must be 1..200");
        ctx.json(attempts.listMine(p.userId(), limit).stream().map(AttemptResponse::of).toList());
    }

    public void getAttempt(Context ctx) {
        var p = AuthMiddleware.principal(ctx);
        long id;
        try { id = Long.parseLong(ctx.pathParam("id")); }
        catch (NumberFormatException e) { throw new ApiException(400, "invalid id"); }
        ctx.json(AttemptResponse.of(attempts.getMine(p.userId(), id)));
    }
}
