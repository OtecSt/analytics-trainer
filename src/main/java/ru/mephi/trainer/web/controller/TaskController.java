package ru.mephi.trainer.web.controller;

import com.fasterxml.jackson.databind.JsonNode;
import io.javalin.http.Context;
import ru.mephi.trainer.exception.ApiException;
import ru.mephi.trainer.security.AuthMiddleware;
import ru.mephi.trainer.service.AttemptService;
import ru.mephi.trainer.service.TaskService;
import ru.mephi.trainer.web.dto.Dtos.SubmitAttemptResponse;
import ru.mephi.trainer.web.dto.Dtos.TaskDetailsResponse;

public class TaskController {

    private final TaskService taskService;
    private final AttemptService attemptService;

    public TaskController(TaskService taskService, AttemptService attemptService) {
        this.taskService = taskService;
        this.attemptService = attemptService;
    }

    public void getOne(Context ctx) {
        AuthMiddleware.principal(ctx);
        long id = pathLong(ctx);
        var t = taskService.get(id);
        ctx.json(TaskDetailsResponse.of(t.task(), t.options()));
    }

    public void submit(Context ctx) {
        var p = AuthMiddleware.principal(ctx);
        long id = pathLong(ctx);
        JsonNode body;
        try { body = ctx.bodyAsClass(JsonNode.class); }
        catch (Exception e) { throw new ApiException(400, "invalid JSON body"); }

        // Поддерживаем оба формата: {"answer": {...}} либо просто плоский payload
        JsonNode answer = body != null && body.has("answer") ? body.get("answer") : body;

        AttemptService.SubmitResult result = attemptService.submit(p.userId(), id, answer);
        ctx.status(201).json(SubmitAttemptResponse.of(result));
    }

    private long pathLong(Context ctx) {
        try { return Long.parseLong(ctx.pathParam("id")); }
        catch (NumberFormatException e) { throw new ApiException(400, "invalid id"); }
    }
}
