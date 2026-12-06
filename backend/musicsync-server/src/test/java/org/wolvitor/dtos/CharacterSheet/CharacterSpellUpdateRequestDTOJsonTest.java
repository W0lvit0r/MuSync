package org.wolvitor.dtos.CharacterSheet;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;

import static org.assertj.core.api.Assertions.assertThat;

// Same mechanism SpellRequestDTOJsonTest/CatalogItemRequestJsonTest isolate
// for their Optional fields, here for CharacterSpellUpdateRequestDTO.classId
// (task-4-brief.md): whether Jackson's jdk8 module (registered by
// Jackson2ObjectMapperBuilder.json().build(), the same builder the app's
// ObjectMapper uses) can tell an omitted "classId" key apart from an
// explicit "classId": null. PATCH's row-selection logic
// (CharacterSpellService.resolveRowForPatch) depends on exactly this
// distinction: absent means "the unique row, if there is one", explicit
// null means "the row with no class link".
class CharacterSpellUpdateRequestDTOJsonTest {

    private final ObjectMapper objectMapper = Jackson2ObjectMapperBuilder.json().build();

    @Test
    void omittedClassIdKeyDeserializesToNull() throws Exception {
        CharacterSpellUpdateRequestDTO request = objectMapper.readValue(
                "{\"prepared\":false}", CharacterSpellUpdateRequestDTO.class);

        assertThat(request.getClassId()).isNull();
    }

    @Test
    void explicitNullClassIdDeserializesToEmptyOptional() throws Exception {
        CharacterSpellUpdateRequestDTO request = objectMapper.readValue(
                "{\"prepared\":false,\"classId\":null}", CharacterSpellUpdateRequestDTO.class);

        assertThat(request.getClassId()).isNotNull().isEmpty();
    }

    @Test
    void explicitClassIdDeserializesToThatValue() throws Exception {
        CharacterSpellUpdateRequestDTO request = objectMapper.readValue(
                "{\"prepared\":false,\"classId\":5}", CharacterSpellUpdateRequestDTO.class);

        assertThat(request.getClassId()).contains(5L);
    }
}
