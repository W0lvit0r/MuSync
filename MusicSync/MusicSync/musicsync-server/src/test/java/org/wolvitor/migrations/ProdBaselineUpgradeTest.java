package org.wolvitor.migrations;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.CoreMigrationType;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.output.MigrateResult;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

// Simulates prod's first Flyway start: the V1 schema already exists (created by
// Hibernate over time), but there is no flyway_schema_history table yet. With
// baseline-on-migrate, Flyway must record V1 as the baseline without executing
// it, and then apply every later script.
@Testcontainers(disabledWithoutDocker = true)
class ProdBaselineUpgradeTest {

    @Test
    void baselineOnMigrateSkipsV1AndAppliesEveryLaterScript() {
        DataSource prodLike = PostgresTestContainer.newDatabase("prod_like");
        MigrationTestSupport.flyway(prodLike).target("1").load().migrate();
        new JdbcTemplate(prodLike).execute("DROP TABLE flyway_schema_history");

        Flyway prodFlyway = MigrationTestSupport.flyway(prodLike)
                .baselineOnMigrate(true)
                .baselineVersion("1")
                .load();
        MigrateResult result = prodFlyway.migrate();

        assertThat(result.success).isTrue();
        MigrationInfo[] applied = prodFlyway.info().applied();
        assertThat(applied[0].getType()).isEqualTo(CoreMigrationType.BASELINE);
        assertThat(applied[0].getVersion().getVersion()).isEqualTo("1");
        assertThat(Arrays.stream(applied).skip(1))
                .allSatisfy(info -> assertThat(info.getVersion().isNewerThan("1")).isTrue());
        assertThat(prodFlyway.info().pending()).isEmpty();
    }
}
