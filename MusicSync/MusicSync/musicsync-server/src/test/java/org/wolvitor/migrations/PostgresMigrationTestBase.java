package org.wolvitor.migrations;

import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Testcontainers;

// Base for tests that need the real, Flyway-migrated PostgreSQL schema.
// Context startup runs every script in db/migration against the shared
// container and then lets Hibernate validate the result against the
// entities -- a missing table/column or a type mismatch fails the context,
// and with it every test in the subclass.
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers(disabledWithoutDocker = true)
@TestPropertySource(properties = {
        "spring.flyway.enabled=true",
        "spring.jpa.hibernate.ddl-auto=validate"
})
public abstract class PostgresMigrationTestBase {

    @DynamicPropertySource
    static void postgresProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> PostgresTestContainer.get().getJdbcUrl());
        registry.add("spring.datasource.username", () -> PostgresTestContainer.get().getUsername());
        registry.add("spring.datasource.password", () -> PostgresTestContainer.get().getPassword());
    }

    protected static PostgreSQLContainer<?> container() {
        return PostgresTestContainer.get();
    }
}
