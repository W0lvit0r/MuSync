package org.wolvitor.dtos.Classes;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.ActionType;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// Lives in musicsync-server's test tree, not musicsync-common's, even
// though ActionDTO itself is a musicsync-common class -- musicsync-common
// has no JUnit/AssertJ/Jackson test dependencies of its own (it has never
// had a test suite before this feature), and adding a full test
// infrastructure to that module was out of scope for this plan.
class ActionDTOSerializationTest {

    @Test
    void serializesTheAttackFieldAsIsAttack() throws Exception {
        ActionDTO dto = new ActionDTO(1L, ActionType.BONUS_ACTION, true, "Rage", null, null, null, null, null, List.of());

        String json = new ObjectMapper().writeValueAsString(dto);

        assertThat(json).contains("\"isAttack\":true");
        assertThat(json).doesNotContain("\"attack\"");
    }

    @Test
    void deserializesIsAttackBackIntoTheAttackField() throws Exception {
        String json = "{\"id\":1,\"actionType\":\"BONUS_ACTION\",\"isAttack\":true,\"description\":\"Rage\",\"damages\":[]}";

        ActionDTO dto = new ObjectMapper().readValue(json, ActionDTO.class);

        assertThat(dto.isAttack()).isTrue();
    }

    @Test
    void writesAttackModifierAndWeaponAttack() throws Exception {
        ActionDTO dto = new ActionDTO(1L, ActionType.ACTION, true, "Longsword", null, Ability.STR, 5, null, null, List.of());
        dto.setAttackModifier(1);
        dto.setWeaponAttack(true);

        String json = new ObjectMapper().writeValueAsString(dto);

        assertThat(json).contains("\"attackModifier\":1").contains("\"weaponAttack\":true").contains("\"isAttack\":true");
    }
}
