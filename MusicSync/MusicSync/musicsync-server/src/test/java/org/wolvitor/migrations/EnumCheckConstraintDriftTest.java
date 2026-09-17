package org.wolvitor.migrations;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import javax.sql.DataSource;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

// Hibernate generates "check (col in (...))" for every @Enumerated(STRING)
// column, and PostgreSQL names it <table>_<column>_check. ddl-auto=update
// never refreshed those constraints when an enum gained values, and Flyway
// only changes what a script says -- so this test compares the CHECK
// constraints of the Flyway-migrated schema with the ones Hibernate would
// create for the current entities. A migration that adds or changes an enum
// column must write the same constraint name and the same value set.
class EnumCheckConstraintDriftTest extends PostgresMigrationTestBase {

    private static final Path HIBERNATE_CREATE_SCRIPT = createTempFile();

    private static final Pattern QUOTED_VALUE = Pattern.compile("'([^']*)'");

    private static final String CHECK_CONSTRAINTS_SQL = """
            SELECT c.relname AS table_name, con.conname AS constraint_name,
                   pg_get_constraintdef(con.oid) AS definition
            FROM pg_constraint con
            JOIN pg_class c ON c.oid = con.conrelid
            JOIN pg_namespace n ON n.oid = c.relnamespace
            WHERE con.contype = 'c' AND n.nspname = 'public'
            """;

    @DynamicPropertySource
    static void hibernateCreateScript(DynamicPropertyRegistry registry) {
        registry.add("spring.jpa.properties.jakarta.persistence.schema-generation.scripts.action", () -> "create");
        registry.add("spring.jpa.properties.jakarta.persistence.schema-generation.scripts.create-target",
                HIBERNATE_CREATE_SCRIPT::toString);
        registry.add("spring.jpa.properties.hibernate.hbm2ddl.delimiter", () -> ";");
        registry.add("spring.jpa.properties.hibernate.hbm2ddl.schema-generation.script.append", () -> "false");
    }

    @Autowired
    private DataSource migratedDataSource;

    @Test
    void migratedEnumCheckConstraintsMatchTheEntities() throws IOException {
        DataSource hibernateReference = PostgresTestContainer.newDatabase("hibernate_reference");
        JdbcTemplate reference = new JdbcTemplate(hibernateReference);
        for (String statement : Files.readString(HIBERNATE_CREATE_SCRIPT).split(";\\R")) {
            if (!statement.isBlank()) {
                reference.execute(statement);
            }
        }

        Map<String, Set<String>> expected = checkConstraintValues(reference);
        Map<String, Set<String>> actual = checkConstraintValues(new JdbcTemplate(migratedDataSource));

        assertThat(expected).as("Hibernate reference schema has enum CHECK constraints").isNotEmpty();
        assertThat(actual).as("enum CHECK constraints of the Flyway-migrated schema")
                .containsAllEntriesOf(expected);
    }

    // "<table>.<constraint>" -> quoted values inside the constraint definition,
    // in definition order. Only constraints with quoted values (enum lists)
    // are compared.
    private static Map<String, Set<String>> checkConstraintValues(JdbcTemplate jdbc) {
        Map<String, Set<String>> result = new TreeMap<>();
        jdbc.query(CHECK_CONSTRAINTS_SQL, rs -> {
            Set<String> values = new LinkedHashSet<>();
            Matcher matcher = QUOTED_VALUE.matcher(rs.getString("definition"));
            while (matcher.find()) {
                values.add(matcher.group(1));
            }
            if (!values.isEmpty()) {
                result.put(rs.getString("table_name") + "." + rs.getString("constraint_name"), values);
            }
        });
        return result;
    }

    private static Path createTempFile() {
        try {
            Path file = Files.createTempFile("hibernate-reference-schema", ".sql");
            file.toFile().deleteOnExit();
            return file;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
