package org.wolvitor.dtos.Spells;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.wolvitor.enums.Ability;

import static org.assertj.core.api.Assertions.assertThat;

// Isolates the exact mechanism SpellManagementServiceTest's frontend-shaped
// payload test exercises end to end: whether Jackson can tell an omitted key
// apart from an explicit "empty"/"false"/"null" value, for each of the three
// fields on this DTO that need that distinction (damages, attackRoll,
// saveAbility) because a real caller (buildSpellRequest) omits all three.
class SpellRequestDTOJsonTest {

    private final ObjectMapper objectMapper = Jackson2ObjectMapperBuilder.json().build();

    @Test
    void omittedDamagesKeyDeserializesToNull() throws Exception {
        SpellRequestDTO request = objectMapper.readValue("{\"name\":\"Fireball\"}", SpellRequestDTO.class);

        assertThat(request.getDamages()).isNull();
    }

    @Test
    void explicitEmptyDamagesArrayDeserializesToEmptyNonNullList() throws Exception {
        SpellRequestDTO request = objectMapper.readValue(
                "{\"name\":\"Fireball\",\"damages\":[]}", SpellRequestDTO.class);

        assertThat(request.getDamages()).isNotNull().isEmpty();
    }

    @Test
    void populatedDamagesArrayDeserializesToThatList() throws Exception {
        SpellRequestDTO request = objectMapper.readValue(
                "{\"name\":\"Fireball\",\"damages\":[{\"die\":\"D6\",\"amount\":8,\"damageType\":\"FIRE\"}]}",
                SpellRequestDTO.class);

        assertThat(request.getDamages()).hasSize(1);
        assertThat(request.getDamages().get(0).getDamageType().name()).isEqualTo("FIRE");
    }

    @Test
    void omittedAttackRollKeyDeserializesToNull() throws Exception {
        SpellRequestDTO request = objectMapper.readValue("{\"name\":\"Fireball\"}", SpellRequestDTO.class);

        assertThat(request.getAttackRoll()).isNull();
    }

    @Test
    void explicitFalseAttackRollDeserializesToFalse() throws Exception {
        SpellRequestDTO request = objectMapper.readValue(
                "{\"name\":\"Fireball\",\"attackRoll\":false}", SpellRequestDTO.class);

        assertThat(request.getAttackRoll()).isFalse();
    }

    @Test
    void omittedSaveAbilityKeyDeserializesToNull() throws Exception {
        SpellRequestDTO request = objectMapper.readValue("{\"name\":\"Fireball\"}", SpellRequestDTO.class);

        assertThat(request.getSaveAbility()).isNull();
    }

    @Test
    void explicitNullSaveAbilityDeserializesToEmptyOptional() throws Exception {
        SpellRequestDTO request = objectMapper.readValue(
                "{\"name\":\"Fireball\",\"saveAbility\":null}", SpellRequestDTO.class);

        assertThat(request.getSaveAbility()).isNotNull().isEmpty();
    }

    @Test
    void explicitSaveAbilityDeserializesToThatValue() throws Exception {
        SpellRequestDTO request = objectMapper.readValue(
                "{\"name\":\"Fireball\",\"saveAbility\":\"DEX\"}", SpellRequestDTO.class);

        assertThat(request.getSaveAbility()).contains(Ability.DEX);
    }
}
