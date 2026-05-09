package ru.mephi.trainer.web.controller;

import io.javalin.http.Context;
import ru.mephi.trainer.exception.ApiException;
import ru.mephi.trainer.service.AuthService;
import ru.mephi.trainer.web.dto.Dtos.AuthRequest;
import ru.mephi.trainer.web.dto.Dtos.AuthResponse;

public class AuthController {

    private final AuthService auth;

    public AuthController(AuthService auth) { this.auth = auth; }

    public void register(Context ctx) {
        AuthRequest body = body(ctx);
        var r = auth.register(body.username(), body.password());
        ctx.status(201).json(AuthResponse.of(r.token(), r.user()));
    }

    public void login(Context ctx) {
        AuthRequest body = body(ctx);
        var r = auth.login(body.username(), body.password());
        ctx.status(200).json(AuthResponse.of(r.token(), r.user()));
    }

    private AuthRequest body(Context ctx) {
        try { return ctx.bodyAsClass(AuthRequest.class); }
        catch (Exception e) { throw new ApiException(400, "invalid request body"); }
    }
}
