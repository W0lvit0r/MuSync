package org.wolvitor.migrations;

import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.PostgreSQLContainer;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.atomic.AtomicInteger;

// One PostgreSQL 16 container for the whole test JVM (prod runs PostgreSQL 16).
// Deliberately not a JUnit-managed @Container: JUnit would stop it after each
// test class while Spring's cached test contexts still point at its port.
// Testcontainers' Ryuk sidecar removes it when the JVM exits.
public final class PostgresTestContainer {

    // Spring caches one test context per distinct configuration, each with its
    // own connection pool, and they all stay open for the whole run. Postgres'
    // default of 100 connections runs out on a full `mvn test` ("too many
    // clients already"), so the test container allows more.
    private static final PostgreSQLContainer<?> CONTAINER = new PostgreSQLContainer<>("postgres:16-alpine")
            .withCommand("postgres", "-c", "max_connections=500");
    private static final AtomicInteger DATABASE_COUNTER = new AtomicInteger();

    private PostgresTestContainer() {
    }

    // start() is a no-op once the container runs, so every caller can call this.
    public static synchronized PostgreSQLContainer<?> get() {
        CONTAINER.start();
        return CONTAINER;
    }

    // An empty database of its own, for tests that must control the migration
    // state themselves (data migrations, the prod baseline path) without
    // disturbing the shared database the Spring test contexts use.
    public static DataSource newDatabase(String prefix) {
        PostgreSQLContainer<?> container = get();
        String name = prefix + "_" + DATABASE_COUNTER.incrementAndGet();
        try (Connection connection = adminDataSource(container).getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE DATABASE " + name);
        } catch (SQLException e) {
            throw new IllegalStateException("could not create test database " + name, e);
        }
        String url = container.getJdbcUrl().replace("/" + container.getDatabaseName(), "/" + name);
        return new DriverManagerDataSource(url, container.getUsername(), container.getPassword());
    }

    private static DataSource adminDataSource(PostgreSQLContainer<?> container) {
        return new DriverManagerDataSource(container.getJdbcUrl(), container.getUsername(), container.getPassword());
    }
}
