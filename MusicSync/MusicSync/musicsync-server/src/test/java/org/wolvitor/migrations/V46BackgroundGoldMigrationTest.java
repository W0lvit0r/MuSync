package org.wolvitor.migrations;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// V46: the backgrounds a character has received gold from, so switching back
// to one adds no gold again. The backfill records the linked background of
// every native character (it received that gold when it took it).
@Testcontainers(disabledWithoutDocker = true)
class V46BackgroundGoldMigrationTest {

    private JdbcTemplate jdbc;

    private void migrate(String name, String target) {
        DataSource db = PostgresTestContainer.newDatabase(name);
        MigrationTestSupport.flyway(db).target(target).load().migrate();
        jdbc = new JdbcTemplate(db);
    }

    private void migrateRest() {
        MigrationTestSupport.flyway(jdbc.getDataSource()).load().migrate();
    }

    private Long background(String name) {
        return jdbc.queryForObject(
                "INSERT INTO backgrounds (campaign_id, name) VALUES (1, ?) RETURNING id", Long.class, name);
    }

    private Long character(String name, Long background, boolean imported) {
        return jdbc.queryForObject("""
                INSERT INTO characters (campaign_id, owner_id, name, heroic_inspiration, manual_review,
                    saving_throw_strength_proficient, saving_throw_dexterity_proficient,
                    saving_throw_constitution_proficient, saving_throw_intelligence_proficient,
                    saving_throw_wisdom_proficient, saving_throw_charisma_proficient, background_id, imported)
                VALUES (1, 5, ?, false, false, false, false, false, false, false, false, ?, ?)
                RETURNING id
                """, Long.class, name, background, imported);
    }

    private List<Map<String, Object>> rows() {
        return jdbc.queryForList("SELECT character_id, background_id FROM character_background_gold "
                + "ORDER BY character_id, background_id");
    }

    @Test
    void backfillRecordsTheLinkedBackgroundOfNativeCharacters() {
        migrate("v46_backfill", "45");
        Long acolyte = background("Acolyte");
        Long sage = background("Sage");
        Long nativeAcolyte = character("Native Acolyte", acolyte, false);
        Long nativeSage = character("Native Sage", sage, false);
        character("Native without", null, false);
        character("Imported Acolyte", acolyte, true);

        migrateRest();

        assertThat(rows()).containsExactly(
                Map.of("character_id", nativeAcolyte, "background_id", acolyte),
                Map.of("character_id", nativeSage, "background_id", sage));
    }

    @Test
    void aPairIsRecordedOnce() {
        migrate("v46_unique", "46");
        Long acolyte = background("Acolyte");
        Long c = character("C", null, false);
        jdbc.update("INSERT INTO character_background_gold (character_id, background_id) VALUES (?, ?)", c, acolyte);

        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO character_background_gold (character_id, background_id) VALUES (?, ?)", c, acolyte))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void deletingTheCharacterOrTheBackgroundCascades() {
        migrate("v46_cascade", "46");
        Long acolyte = background("Acolyte");
        Long sage = background("Sage");
        Long kept = character("Kept", null, false);
        Long gone = character("Gone", null, false);
        String insert = "INSERT INTO character_background_gold (character_id, background_id) VALUES (?, ?)";
        jdbc.update(insert, kept, acolyte);
        jdbc.update(insert, kept, sage);
        jdbc.update(insert, gone, acolyte);

        jdbc.update("DELETE FROM characters WHERE id = ?", gone);
        jdbc.update("DELETE FROM backgrounds WHERE id = ?", sage);

        assertThat(rows()).containsExactly(Map.of("character_id", kept, "background_id", acolyte));
    }
}
