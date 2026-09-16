package org.wolvitor.dtos.Classes;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.wolvitor.enums.AdjustableValue;
import org.wolvitor.enums.ConditionEffectMode;
import org.wolvitor.enums.EffectType;
import org.wolvitor.enums.ModificationTargetType;
import org.wolvitor.enums.ModificationType;
import org.wolvitor.enums.SpellAccessType;
import org.wolvitor.enums.ValueSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// Lives alongside ActionDTOSerializationTest for the same reason (see that
// file's comment) -- musicsync-common has no test dependencies of its own.
class EffectDTOSerializationTest {

    @Test
    void serializesAModificationEffectWithItsDiscriminator() throws Exception {
        ModificationEffectDTO modification = new ModificationEffectDTO();
        modification.setId(1L);
        modification.setEffectType(EffectType.MODIFICATION);
        modification.setTargetType(ModificationTargetType.ADJUSTABLE_VALUE);
        modification.setAdjustableValue(AdjustableValue.ARMOR_CLASS);
        modification.setType(ModificationType.SET_BASE);
        modification.setValueSource(ValueSource.FLAT);
        modification.setFlatValue(10);
        modification.setLabel("Unarmored Defense");

        String json = new ObjectMapper().writeValueAsString(modification);

        assertThat(json).contains("\"effectType\":\"MODIFICATION\"");
        assertThat(json).contains("\"targetType\":\"ADJUSTABLE_VALUE\"");
    }

    @Test
    void deserializesAMixedListBackIntoTheCorrectConcreteTypes() throws Exception {
        String json = "["
                + "{\"id\":1,\"effectType\":\"MODIFICATION\",\"targetType\":\"ADJUSTABLE_VALUE\",\"adjustableValue\":\"ARMOR_CLASS\",\"type\":\"SET_BASE\",\"valueSource\":\"FLAT\",\"flatValue\":10,\"label\":\"Unarmored Defense\"},"
                + "{\"id\":2,\"effectType\":\"CONDITION\",\"condition\":\"POISONED\",\"mode\":\"IMMUNE\"},"
                + "{\"id\":3,\"effectType\":\"SPELL\",\"spellId\":5,\"accessType\":\"PERMANENT\"}"
                + "]";

        List<EffectDTO> effects = new ObjectMapper().readValue(json, new TypeReference<List<EffectDTO>>() {
        });

        assertThat(effects.get(0)).isInstanceOf(ModificationEffectDTO.class);
        assertThat(effects.get(1)).isInstanceOf(ConditionEffectDTO.class);
        assertThat(((ConditionEffectDTO) effects.get(1)).getMode()).isEqualTo(ConditionEffectMode.IMMUNE);
        assertThat(effects.get(2)).isInstanceOf(SpellEffectDTO.class);
        assertThat(((SpellEffectDTO) effects.get(2)).getAccessType()).isEqualTo(SpellAccessType.PERMANENT);
        assertThat(effects.get(0).getEffectType()).isEqualTo(EffectType.MODIFICATION);
        assertThat(effects.get(1).getEffectType()).isEqualTo(EffectType.CONDITION);
        assertThat(effects.get(2).getEffectType()).isEqualTo(EffectType.SPELL);
    }

    @Test
    void requestDtoDeserializesPolymorphicallyToo() throws Exception {
        String json = "{\"effectType\":\"CONDITION\",\"condition\":\"POISONED\",\"mode\":\"APPLY\"}";

        EffectRequestDTO request = new ObjectMapper().readValue(json, EffectRequestDTO.class);

        assertThat(request).isInstanceOf(ConditionEffectRequestDTO.class);
        assertThat(((ConditionEffectRequestDTO) request).getMode()).isEqualTo(ConditionEffectMode.APPLY);
        assertThat(request.getEffectType()).isEqualTo(EffectType.CONDITION);
    }
}
