package org.wolvitor.migrations;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// V25: character_spells gains a nullable character_class_id, so a
// character_spells row can say which of the character's class entries it
// was prepared through -- needed once the same spell can be prepared
// through two different classes (a Cleric/Wizard), each with its own save
// DC. The unique constraint widens from (character_id, spell_id) to
// (character_id, spell_id, character_class_id) to permit exactly that
// second row. Pre-existing rows are backfilled to the character's one
// spellcasting class entry only where exactly one exists -- a multiclass
// character's rows are left null rather than guessed at.
@Testcontainers(disabledWithoutDocker = true)
class CharacterSpellClassLinkMigrationTest {

    @Test
    void singleCasterRowIsBackfilledToItsOneSpellcastingClassEntry() {
        DataSource db = PostgresTestContainer.newDatabase("character_spell_class_link_single");
        MigrationTestSupport.flyway(db).target("23").load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(db);

        long characterId = insertMinimalCharacter(jdbc);
        long classEntryId = jdbc.queryForObject(
                "INSERT INTO character_classes (level, character_id, name) VALUES (5, ?, 'Wizard') RETURNING id",
                Long.class, characterId);
        // What makes a class entry "spellcasting" for this backfill: it has
        // at least one spell_classes child row (the DC/attack-bonus data).
        jdbc.update(
                "INSERT INTO spell_classes (character_class_id, name) VALUES (?, 'Wizard')", classEntryId);
        long spellId = insertMinimalSpell(jdbc);
        long characterSpellId = jdbc.queryForObject(
                "INSERT INTO character_spells (known, prepared, character_id, spell_id) VALUES (true, true, ?, ?) RETURNING id",
                Long.class, characterId, spellId);

        MigrationTestSupport.flyway(db).load().migrate();

        assertThat(jdbc.queryForObject(
                "SELECT character_class_id FROM character_spells WHERE id = ?", Long.class, characterSpellId))
                .isEqualTo(classEntryId);
    }

    @Test
    void multiclassCharacterRowIsLeftNullRatherThanGuessed() {
        DataSource db = PostgresTestContainer.newDatabase("character_spell_class_link_multiclass");
        MigrationTestSupport.flyway(db).target("23").load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(db);

        long characterId = insertMinimalCharacter(jdbc);
        long wizardEntryId = jdbc.queryForObject(
                "INSERT INTO character_classes (level, character_id, name) VALUES (3, ?, 'Wizard') RETURNING id",
                Long.class, characterId);
        jdbc.update("INSERT INTO spell_classes (character_class_id, name) VALUES (?, 'Wizard')", wizardEntryId);
        long clericEntryId = jdbc.queryForObject(
                "INSERT INTO character_classes (level, character_id, name) VALUES (2, ?, 'Cleric') RETURNING id",
                Long.class, characterId);
        jdbc.update("INSERT INTO spell_classes (character_class_id, name) VALUES (?, 'Cleric')", clericEntryId);
        long spellId = insertMinimalSpell(jdbc);
        long characterSpellId = jdbc.queryForObject(
                "INSERT INTO character_spells (known, prepared, character_id, spell_id) VALUES (true, true, ?, ?) RETURNING id",
                Long.class, characterId, spellId);

        MigrationTestSupport.flyway(db).load().migrate();

        assertThat(jdbc.queryForObject(
                "SELECT character_class_id FROM character_spells WHERE id = ?", Long.class, characterSpellId))
                .isNull();
    }

    @Test
    void widenedUniqueConstraintRejectsAGenuineDuplicateCharacterSpellClassTriple() {
        DataSource db = PostgresTestContainer.newDatabase("character_spell_class_link_duplicate");
        MigrationTestSupport.flyway(db).load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(db);

        long characterId = insertMinimalCharacter(jdbc);
        long classEntryId = jdbc.queryForObject(
                "INSERT INTO character_classes (level, character_id, name) VALUES (5, ?, 'Wizard') RETURNING id",
                Long.class, characterId);
        long spellId = insertMinimalSpell(jdbc);
        jdbc.update(
                "INSERT INTO character_spells (known, prepared, character_id, spell_id, character_class_id) "
                        + "VALUES (true, true, ?, ?, ?)",
                characterId, spellId, classEntryId);

        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO character_spells (known, prepared, character_id, spell_id, character_class_id) "
                        + "VALUES (true, true, ?, ?, ?)",
                characterId, spellId, classEntryId))
                .isInstanceOf(DataIntegrityViolationException.class);

        // But the same character+spell through a DIFFERENT class is fine --
        // the whole point of the widened constraint.
        long otherClassEntryId = jdbc.queryForObject(
                "INSERT INTO character_classes (level, character_id, name) VALUES (5, ?, 'Cleric') RETURNING id",
                Long.class, characterId);
        jdbc.update(
                "INSERT INTO character_spells (known, prepared, character_id, spell_id, character_class_id) "
                        + "VALUES (true, true, ?, ?, ?)",
                characterId, spellId, otherClassEntryId);
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM character_spells WHERE character_id = ? AND spell_id = ?",
                Integer.class, characterId, spellId))
                .isEqualTo(2);
    }

    // Minimal insert satisfying characters' NOT NULL columns per
    // V1__baseline.sql -- same helper shape as CharacterClassLinkMigrationTest.
    private static long insertMinimalCharacter(JdbcTemplate jdbc) {
        return jdbc.queryForObject("""
                INSERT INTO characters (heroic_inspiration, manual_review,
                    saving_throw_strength_proficient, saving_throw_dexterity_proficient,
                    saving_throw_constitution_proficient, saving_throw_intelligence_proficient,
                    saving_throw_wisdom_proficient, saving_throw_charisma_proficient)
                VALUES (false, false, false, false, false, false, false, false)
                RETURNING id
                """, Long.class);
    }

    // Minimal insert satisfying spells' NOT NULL columns -- same shape as
    // SpellOwnedDamagesMigrationTest's.
    private static long insertMinimalSpell(JdbcTemplate jdbc) {
        return jdbc.queryForObject("""
                INSERT INTO spells (casting_time_amount, concentration, duration, material_component,
                    ritual, somatic_component, verbal_component, level)
                VALUES (1, false, 0, false, false, false, false, 3) RETURNING id
                """, Long.class);
    }
}
