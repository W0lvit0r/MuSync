package org.wolvitor.Inventory.services;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.wolvitor.dtos.Inventory.ArmorStatsRequestDTO;
import org.wolvitor.dtos.Inventory.CatalogItemRequestDTO;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

// Spring Boot's ObjectMapper registers the jdk8 module, which is what makes
// "absent" and "null" distinguishable in CatalogItemRequestDTO.
class CatalogItemRequestJsonTest {

    private final ObjectMapper objectMapper = Jackson2ObjectMapperBuilder.json().build();

    @Test
    void absentFieldsStayNullAndExplicitNullsBecomeEmptyOptionals() throws Exception {
        CatalogItemRequestDTO request = objectMapper.readValue(
                "{\"name\":\"Hide of the Bear\",\"description\":null,\"isAttunable\":true," +
                        "\"armor\":{\"ability\":null,\"maxAbilityBonus\":3}}",
                CatalogItemRequestDTO.class);

        assertThat(request.getName()).isEqualTo("Hide of the Bear");
        assertThat(request.getDescription()).isEmpty();
        assertThat(request.getValue()).isNull();
        assertThat(request.getWeight()).isNull();
        assertThat(request.getAttunable()).isTrue();
        assertThat(request.getArmor().getAbility()).isEmpty();
        assertThat(request.getArmor().getMaxAbilityBonus()).contains(3);
        assertThat(request.getArmor().getStrRequirement()).isNull();
        assertThat(request.getArmor().getBaseArmorId()).isNull();
    }

    @Test
    void serializingKeepsTheDistinction() throws Exception {
        ArmorStatsRequestDTO armor = new ArmorStatsRequestDTO();
        armor.setAbility(Optional.empty());
        armor.setMaxAbilityBonus(Optional.of(1));
        CatalogItemRequestDTO request = new CatalogItemRequestDTO();
        request.setDescription(Optional.empty());
        request.setArmor(armor);

        String json = objectMapper.writeValueAsString(request);
        CatalogItemRequestDTO roundTripped = objectMapper.readValue(json, CatalogItemRequestDTO.class);

        assertThat(json).doesNotContain("\"name\"").doesNotContain("\"weight\"");
        assertThat(roundTripped.getDescription()).isEmpty();
        assertThat(roundTripped.getWeight()).isNull();
        assertThat(roundTripped.getArmor().getAbility()).isEmpty();
        assertThat(roundTripped.getArmor().getMaxAbilityBonus()).contains(1);
    }
}
