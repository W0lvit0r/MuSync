package org.wolvitor.migrations;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

class FlywayMigrationTest extends PostgresMigrationTestBase {

    @Autowired
    private Flyway flyway;

    // Reaching this test at all means Hibernate's ddl-auto=validate accepted
    // the migrated schema (the context would have failed otherwise).
    @Test
    void everyMigrationIsAppliedToAFreshDatabase() {
        assertThat(flyway.info().pending()).isEmpty();
        assertThat(Arrays.stream(flyway.info().applied()).map(MigrationInfo::getVersion).map(Object::toString))
                .contains("1");
    }
}
