package ru.mephi.trainer.web.controller;

import io.javalin.http.Context;
import ru.mephi.trainer.exception.ApiException;
import ru.mephi.trainer.security.AuthMiddleware;
import ru.mephi.trainer.service.TrainerService;
import ru.mephi.trainer.web.dto.Dtos.TrainerDetailsResponse;
import ru.mephi.trainer.web.dto.Dtos.TrainerListItemResponse;

public class TrainerController {

    private final TrainerService trainers;

    public TrainerController(TrainerService trainers) { this.trainers = trainers; }

    public void list(Context ctx) {
        var p = AuthMiddleware.principal(ctx);
        ctx.json(trainers.listForUser(p.userId()).stream()
                .map(TrainerListItemResponse::of)
                .toList());
    }

    public void getOne(Context ctx) {
        var p = AuthMiddleware.principal(ctx);
        long id = pathLong(ctx);
        ctx.json(TrainerDetailsResponse.of(trainers.getForUser(p.userId(), id)));
    }

    private long pathLong(Context ctx) {
        try { return Long.parseLong(ctx.pathParam("id")); }
        catch (NumberFormatException e) { throw new ApiException(400, "invalid id"); }
    }
}
