package org.wolvitor.migrations;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// V41: subclasses gain a nullable spell_list_class_id, the class whose spell
// list a casting subclass (Eldritch Knight) uses. ON DELETE RESTRICT: a class
// a subclass names cannot be deleted from under it.
@Testcontainers(disabledWithoutDocker = true)
class V41SubclassSpellListClassTest {

    @Test
    void columnIsNullableAndAClassItNamesCannotBeDeleted() {
        DataSource db = PostgresTestContainer.newDatabase("v41_subclass_spell_list");
        MigrationTestSupport.flyway(db).target("41").load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(db);

        assertThat(jdbc.queryForObject(
                "SELECT is_nullable FROM information_schema.columns "
                        + "WHERE table_name = 'subclasses' AND column_name = 'spell_list_class_id'",
                String.class)).isEqualTo("YES");

        Long fighter = jdbc.queryForObject(
                "INSERT INTO classes (campaign_id, name) VALUES (1, 'Fighter') RETURNING id", Long.class);
        Long wizard = jdbc.queryForObject(
                "INSERT INTO classes (campaign_id, name) VALUES (1, 'Wizard') RETURNING id", Long.class);
        Long subclass = jdbc.queryForObject(
                "INSERT INTO subclasses (class_id, name, spell_list_class_id) VALUES (?, 'Eldritch Knight', ?) RETURNING id",
                Long.class, fighter, wizard);

        assertThat(jdbc.queryForObject(
                "SELECT spell_list_class_id FROM subclasses WHERE id = ?", Long.class, subclass)).isEqualTo(wizard);
        assertThatThrownBy(() -> jdbc.update("DELETE FROM classes WHERE id = ?", wizard))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
