package org.wolvitor.Classes;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.wolvitor.dtos.Classes.UpdateClassRequestDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.CasterProgression;
import org.wolvitor.enums.Die;

import static org.assertj.core.api.Assertions.assertThat;

// Pins the exact key sets the real frontend caller sends to
// PUT /{campaignId}/classes/{classId}: classesService.renameClass sends
// only {name} today, and a rules-editing caller is expected to add
// casterProgression, then hitDie/mainAbilities, on top -- never any of
// those alone without the ones before it. Every field on
// UpdateClassRequestDTO means "leave unchanged" when its key is absent, so
// this proves Jackson actually leaves each omitted key null instead of
// defaulting it to something else (an empty list, for instance).
class UpdateClassRequestDTOJsonTest {

    private final ObjectMapper objectMapper = Jackson2ObjectMapperBuilder.json().build();

    @Test
    void nameOnlyLeavesCasterProgressionHitDieAndMainAbilitiesNull() throws Exception {
        UpdateClassRequestDTO request = objectMapper.readValue(
                "{\"name\":\"Runeblade\"}", UpdateClassRequestDTO.class);

        assertThat(request.getName()).isEqualTo("Runeblade");
        assertThat(request.getCasterProgression()).isNull();
        assertThat(request.getHitDie()).isNull();
        assertThat(request.getMainAbilities()).isNull();
    }

    @Test
    void nameAndCasterProgressionLeaveHitDieAndMainAbilitiesNull() throws Exception {
        UpdateClassRequestDTO request = objectMapper.readValue(
                "{\"name\":\"Runeblade\",\"casterProgression\":\"FULL\"}", UpdateClassRequestDTO.class);

        assertThat(request.getName()).isEqualTo("Runeblade");
        assertThat(request.getCasterProgression()).isEqualTo(CasterProgression.FULL);
        assertThat(request.getHitDie()).isNull();
        assertThat(request.getMainAbilities()).isNull();
    }

    @Test
    void allFourKeysDeserializeToTheirValues() throws Exception {
        UpdateClassRequestDTO request = objectMapper.readValue(
                "{\"name\":\"Runeblade\",\"casterProgression\":\"FULL\",\"hitDie\":\"D10\",\"mainAbilities\":[\"STR\",\"INT\"]}",
                UpdateClassRequestDTO.class);

        assertThat(request.getName()).isEqualTo("Runeblade");
        assertThat(request.getCasterProgression()).isEqualTo(CasterProgression.FULL);
        assertThat(request.getHitDie()).isEqualTo(Die.D10);
        assertThat(request.getMainAbilities()).containsExactly(Ability.STR, Ability.INT);
    }
}
