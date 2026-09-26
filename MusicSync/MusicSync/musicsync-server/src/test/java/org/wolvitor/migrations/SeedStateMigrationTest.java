package org.wolvitor.migrations;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// V34 (E0 spell-seed infra, umbrella spec D12): which version of each
// committed seed file has been applied, so startup seeders skip
// re-applying and rows don't churn. Shared by every later content seeder.
//
// NOT_SUPPORTED: mixes an expected constraint violation with a following
// successful insert in the same method; a failed statement aborts the
// ambient transaction on real Postgres, so this opts out of @DataJpaTest's
// per-test transaction and cleans up manually instead of relying on rollback.
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class SeedStateMigrationTest extends PostgresMigrationTestBase {

    @Autowired
    private JdbcTemplate jdbc;

    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM seed_state WHERE seed_name LIKE 'test-%'");
    }

    @Test
    void tableExistsWithExpectedColumns() {
        jdbc.update("INSERT INTO seed_state (seed_name, version) VALUES (?, ?)", "test-spells", 1);

        assertThat(jdbc.queryForObject(
                "SELECT version FROM seed_state WHERE seed_name = ?", Integer.class, "test-spells"))
                .isEqualTo(1);
    }

    @Test
    void seedNameIsPrimaryKey() {
        jdbc.update("INSERT INTO seed_state (seed_name, version) VALUES (?, ?)", "test-dup", 1);

        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO seed_state (seed_name, version) VALUES (?, ?)", "test-dup", 2))
                .isInstanceOf(DataIntegrityViolationException.class);

        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM seed_state WHERE seed_name = ?", Long.class, "test-dup"))
                .isEqualTo(1L);
    }

    @Test
    void versionIsNotNull() {
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO seed_state (seed_name, version) VALUES (?, ?)", "test-null-version", null))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
