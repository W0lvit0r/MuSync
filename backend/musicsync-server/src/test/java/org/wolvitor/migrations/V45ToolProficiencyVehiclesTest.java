package org.wolvitor.migrations;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// V45: a character's tool proficiencies accept the two vehicle kinds and the
// two gaming sets ToolProficiency gained for the PHB backgrounds.
@Testcontainers(disabledWithoutDocker = true)
class V45ToolProficiencyVehiclesTest {

    private static final List<String> NEW_VALUES =
            List.of("VEHICLES_LAND", "VEHICLES_WATER", "DRAGONCHESS_SET", "THREE_DRAGON_ANTE_SET");

    private JdbcTemplate jdbc;

    private void migrate(String name) {
        DataSource db = PostgresTestContainer.newDatabase(name);
        MigrationTestSupport.flyway(db).load().migrate();
        jdbc = new JdbcTemplate(db);
    }

    private Long character() {
        return jdbc.queryForObject("""
                INSERT INTO characters (campaign_id, owner_id, name, heroic_inspiration, manual_review,
                    saving_throw_strength_proficient, saving_throw_dexterity_proficient,
                    saving_throw_constitution_proficient, saving_throw_intelligence_proficient,
                    saving_throw_wisdom_proficient, saving_throw_charisma_proficient)
                VALUES (1, 5, 'V45', false, false, false, false, false, false, false, false)
                RETURNING id
                """, Long.class);
    }

    private void tool(Long character, String proficiency) {
        jdbc.update("INSERT INTO character_tool_proficiencies (character_id, proficiency) VALUES (?, ?)",
                character, proficiency);
    }

    @Test
    void aCharacterRowWithEachNewToolIsAccepted() {
        migrate("v45_new_tools");
        Long character = character();

        NEW_VALUES.forEach(value -> tool(character, value));
        // An old value still goes in.
        tool(character, "DICE_SET");

        assertThat(jdbc.queryForList("SELECT proficiency FROM character_tool_proficiencies WHERE character_id = ?",
                String.class, character)).containsExactlyInAnyOrderElementsOf(
                List.of("VEHICLES_LAND", "VEHICLES_WATER", "DRAGONCHESS_SET", "THREE_DRAGON_ANTE_SET", "DICE_SET"));
    }

    @Test
    void anUnknownToolIsStillRejected() {
        migrate("v45_unknown_tool");
        Long character = character();

        assertThatThrownBy(() -> tool(character, "VEHICLES_AIR"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("character_tool_proficiencies_proficiency_check");
    }
}
