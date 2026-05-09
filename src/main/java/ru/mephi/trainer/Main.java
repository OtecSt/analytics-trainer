package ru.mephi.trainer;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.flywaydb.core.Flyway;
import org.jdbi.v3.core.Jdbi;
import org.jdbi.v3.postgres.PostgresPlugin;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.mephi.trainer.config.AppConfig;
import ru.mephi.trainer.grader.BugHuntGrader;
import ru.mephi.trainer.grader.GraderRegistry;
import ru.mephi.trainer.grader.OpenGrader;
import ru.mephi.trainer.grader.TestGrader;
import ru.mephi.trainer.repository.*;
import ru.mephi.trainer.security.AuthMiddleware;
import ru.mephi.trainer.security.JwtService;
import ru.mephi.trainer.security.PasswordEncoder;
import ru.mephi.trainer.service.*;
import ru.mephi.trainer.web.ApiServer;
import ru.mephi.trainer.web.controller.*;

import javax.sql.DataSource;

public final class Main {

    private static final Logger log = LoggerFactory.getLogger(Main.class);

    public static void main(String[] args) {
        AppConfig cfg = AppConfig.fromEnv();
        log.info("Starting analytics-trainer, db={}@{}:{}/{}",
                cfg.dbUser(), cfg.dbHost(), cfg.dbPort(), cfg.dbName());

        DataSource ds = buildDataSource(cfg);
        runMigrations(ds);

        Jdbi jdbi = Jdbi.create(ds).installPlugin(new PostgresPlugin());

        ObjectMapper mapper = ApiServer.defaultMapper();

        UserRepository userRepo         = new UserRepository();
        TrainerRepository trainerRepo   = new TrainerRepository();
        TaskRepository taskRepo         = new TaskRepository();
        AttemptRepository attemptRepo   = new AttemptRepository();
        ProgressRepository progressRepo = new ProgressRepository();

        PasswordEncoder encoder = new PasswordEncoder();
        JwtService jwt = new JwtService(cfg.jwtSecret(), cfg.jwtTtl());
        AuthMiddleware authMw = new AuthMiddleware(jwt);

        GraderRegistry graders = new GraderRegistry()
                .register(new TestGrader())
                .register(new BugHuntGrader())
                .register(new OpenGrader());

        AuthService authService           = new AuthService(jdbi, userRepo, encoder, jwt);
        TrainerService trainerService     = new TrainerService(jdbi, trainerRepo, taskRepo, progressRepo);
        TaskService taskService           = new TaskService(jdbi, taskRepo);
        AttemptService attemptService     = new AttemptService(jdbi, taskRepo, attemptRepo, progressRepo, userRepo, graders, mapper);
        ProgressService progressService   = new ProgressService(jdbi, userRepo, trainerRepo, progressRepo);
        LeaderboardService leaderboardSvc = new LeaderboardService(jdbi, userRepo);

        authService.ensureAdmin(cfg.adminUsername(), cfg.adminPassword());
        log.info("Admin '{}' ensured", cfg.adminUsername());

        AuthController authC               = new AuthController(authService);
        TrainerController trainerC         = new TrainerController(trainerService);
        TaskController taskC               = new TaskController(taskService, attemptService);
        MeController meC                   = new MeController(progressService, attemptService);
        LeaderboardController leaderboardC = new LeaderboardController(leaderboardSvc);

        ApiServer server = new ApiServer(cfg.appPort(), mapper, authMw,
                authC, trainerC, taskC, meC, leaderboardC);
        var app = server.start();

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            log.info("Shutting down...");
            try { app.stop(); } catch (Exception ignored) {}
            if (ds instanceof HikariDataSource hd) hd.close();
        }, "shutdown-hook"));
    }

    private static DataSource buildDataSource(AppConfig cfg) {
        HikariConfig hc = new HikariConfig();
        hc.setJdbcUrl(cfg.jdbcUrl());
        hc.setUsername(cfg.dbUser());
        hc.setPassword(cfg.dbPassword());
        hc.setMaximumPoolSize(10);
        hc.setMinimumIdle(2);
        hc.setPoolName("trainer-pool");
        hc.setConnectionTimeout(10_000);
        return new HikariDataSource(hc);
    }

    private static void runMigrations(DataSource ds) {
        Flyway flyway = Flyway.configure()
                .dataSource(ds)
                .locations("classpath:db/migration")
                .baselineOnMigrate(true)
                .load();
        flyway.migrate();
        log.info("Flyway migrations applied");
    }

    private Main() {}
}
