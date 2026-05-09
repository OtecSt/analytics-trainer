package ru.mephi.trainer.it;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.flywaydb.core.Flyway;
import org.jdbi.v3.core.Jdbi;
import org.jdbi.v3.postgres.PostgresPlugin;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestInstance;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import ru.mephi.trainer.grader.BugHuntGrader;
import ru.mephi.trainer.grader.GraderRegistry;
import ru.mephi.trainer.grader.OpenGrader;
import ru.mephi.trainer.grader.TestGrader;
import ru.mephi.trainer.repository.*;
import ru.mephi.trainer.security.JwtService;
import ru.mephi.trainer.security.PasswordEncoder;
import ru.mephi.trainer.service.*;

import javax.sql.DataSource;
import java.time.Duration;

@Testcontainers
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public abstract class BaseIntegrationTest {

    @Container
    @SuppressWarnings("resource")
    protected static final PostgreSQLContainer<?> PG = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("trainer")
            .withUsername("trainer")
            .withPassword("trainer");

    protected DataSource dataSource;
    protected Jdbi jdbi;
    protected ObjectMapper mapper = new ObjectMapper();

    protected UserRepository userRepo         = new UserRepository();
    protected TrainerRepository trainerRepo   = new TrainerRepository();
    protected TaskRepository taskRepo         = new TaskRepository();
    protected AttemptRepository attemptRepo   = new AttemptRepository();
    protected ProgressRepository progressRepo = new ProgressRepository();

    protected PasswordEncoder encoder;
    protected JwtService jwt;
    protected AuthService authService;
    protected TrainerService trainerService;
    protected TaskService taskService;
    protected AttemptService attemptService;
    protected ProgressService progressService;
    protected LeaderboardService leaderboardService;
    protected GraderRegistry graders;

    @BeforeAll
    void initInfrastructure() {
        if (!PG.isRunning()) PG.start();

        HikariConfig hc = new HikariConfig();
        hc.setJdbcUrl(PG.getJdbcUrl());
        hc.setUsername(PG.getUsername());
        hc.setPassword(PG.getPassword());
        hc.setMaximumPoolSize(4);
        dataSource = new HikariDataSource(hc);

        Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .load()
                .migrate();

        jdbi = Jdbi.create(dataSource).installPlugin(new PostgresPlugin());

        encoder = new PasswordEncoder();
        jwt = new JwtService("integration-secret-32-chars-min-integration", Duration.ofMinutes(30));
        graders = new GraderRegistry()
                .register(new TestGrader())
                .register(new BugHuntGrader())
                .register(new OpenGrader());

        authService        = new AuthService(jdbi, userRepo, encoder, jwt);
        trainerService     = new TrainerService(jdbi, trainerRepo, taskRepo, progressRepo);
        taskService        = new TaskService(jdbi, taskRepo);
        attemptService     = new AttemptService(jdbi, taskRepo, attemptRepo, progressRepo, userRepo, graders, mapper);
        progressService    = new ProgressService(jdbi, userRepo, trainerRepo, progressRepo);
        leaderboardService = new LeaderboardService(jdbi, userRepo);
    }

    @BeforeEach
    void cleanUserData() {
        // Сиды (тренажёры/задания/опции) оставляем — это данные миграции V3, нужны для тестов.
        // Чистим только пользовательский слой.
        jdbi.useHandle(h -> h.execute("TRUNCATE attempts, user_task_progress, users RESTART IDENTITY CASCADE"));
    }
}
