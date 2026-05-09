package ru.mephi.trainer.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import io.javalin.Javalin;
import io.javalin.json.JavalinJackson;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.mephi.trainer.domain.Role;
import ru.mephi.trainer.exception.ApiException;
import ru.mephi.trainer.security.AuthMiddleware;
import ru.mephi.trainer.web.controller.*;
import ru.mephi.trainer.web.dto.Dtos.ErrorResponse;

public class ApiServer {

    private static final Logger log = LoggerFactory.getLogger(ApiServer.class);

    private final int port;
    private final ObjectMapper mapper;
    private final AuthMiddleware authMw;
    private final AuthController authC;
    private final TrainerController trainerC;
    private final TaskController taskC;
    private final MeController meC;
    private final LeaderboardController leaderboardC;

    public ApiServer(int port,
                     ObjectMapper mapper,
                     AuthMiddleware authMw,
                     AuthController authC,
                     TrainerController trainerC,
                     TaskController taskC,
                     MeController meC,
                     LeaderboardController leaderboardC) {
        this.port = port;
        this.mapper = mapper;
        this.authMw = authMw;
        this.authC = authC;
        this.trainerC = trainerC;
        this.taskC = taskC;
        this.meC = meC;
        this.leaderboardC = leaderboardC;
    }

    public Javalin start() {
        Javalin app = Javalin.create(cfg -> {
            cfg.jsonMapper(new JavalinJackson(mapper, true));
            cfg.showJavalinBanner = false;
        });

        app.before("/api/*", authMw.optional());

        app.get("/healthz", ctx -> ctx.result("ok"));

        // auth (public)
        app.post("/api/auth/register", authC::register);
        app.post("/api/auth/login",    authC::login);

        // trainers (auth)
        app.get("/api/trainers",         trainerC::list);
        app.get("/api/trainers/{id}",    trainerC::getOne);

        // tasks (auth)
        app.get ("/api/tasks/{id}",          taskC::getOne);
        app.post("/api/tasks/{id}/attempts", ctx -> {
            AuthMiddleware.requireRole(ctx, Role.USER, Role.ADMIN);
            taskC.submit(ctx);
        });

        // me (auth)
        app.get("/api/me",                meC::dashboard);
        app.get("/api/me/attempts",       meC::listAttempts);
        app.get("/api/me/attempts/{id}",  meC::getAttempt);

        // leaderboard (public)
        app.get("/api/leaderboard", leaderboardC::top);

        app.exception(ApiException.class, (ex, ctx) ->
                ctx.status(ex.statusCode()).json(ErrorResponse.of(ex.statusCode(), ex.getMessage())));
        app.exception(IllegalArgumentException.class, (ex, ctx) ->
                ctx.status(400).json(ErrorResponse.of(400, ex.getMessage())));
        app.exception(Exception.class, (ex, ctx) -> {
            log.error("Unhandled on {} {}", ctx.method(), ctx.path(), ex);
            ctx.status(500).json(ErrorResponse.of(500, "internal server error"));
        });

        app.start(port);
        log.info("Analytics-trainer started on port {}", port);
        return app;
    }

    public static ObjectMapper defaultMapper() {
        return new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    }
}
