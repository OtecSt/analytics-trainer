package ru.mephi.trainer.config;

import java.time.Duration;

public record AppConfig(
        String dbHost, int dbPort, String dbName, String dbUser, String dbPassword,
        int appPort,
        String jwtSecret, Duration jwtTtl,
        String adminUsername, String adminPassword
) {
    public static AppConfig fromEnv() {
        return new AppConfig(
                env("DB_HOST", "localhost"),
                Integer.parseInt(env("DB_PORT", "5432")),
                env("DB_NAME", "trainer"),
                env("DB_USER", "trainer"),
                env("DB_PASSWORD", "trainer"),
                Integer.parseInt(env("APP_PORT", "8080")),
                env("JWT_SECRET", "dev-secret-please-change-32+chars-min"),
                Duration.ofMinutes(Long.parseLong(env("JWT_TTL_MINUTES", "120"))),
                env("ADMIN_USERNAME", "admin"),
                env("ADMIN_PASSWORD", "admin123")
        );
    }

    public String jdbcUrl() {
        return "jdbc:postgresql://" + dbHost + ":" + dbPort + "/" + dbName;
    }

    private static String env(String key, String dflt) {
        String v = System.getenv(key);
        return (v == null || v.isBlank()) ? dflt : v;
    }
}
