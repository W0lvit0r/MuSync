package org.wolvitor.dtos.Spells;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;

import static org.assertj.core.api.Assertions.assertThat;

// Isolates the exact mechanism SpellManagementServiceTest's frontend-shaped
// payload test exercises end to end: whether Jackson can tell an omitted
// "damages" key apart from an explicit "damages": [] once the DTO no longer
// relies on a field initializer to give it a default.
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
}
