package org.wolvitor.migrations;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.configuration.FluentConfiguration;

import javax.sql.DataSource;

// Programmatic Flyway for tests that drive migrations step by step, e.g.
// flyway(db).target("3").load().migrate() to stop before a data migration,
// insert rows, then migrate the rest.
public final class MigrationTestSupport {

    private MigrationTestSupport() {
    }

    public static FluentConfiguration flyway(DataSource dataSource) {
        return Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration");
    }
}
