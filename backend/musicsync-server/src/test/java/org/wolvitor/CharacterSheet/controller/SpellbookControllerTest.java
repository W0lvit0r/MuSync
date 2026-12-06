package org.wolvitor.CharacterSheet.controller;

import org.wolvitor.common.auth.AuthContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.wolvitor.CharacterSheet.services.SpellbookService;
import org.wolvitor.common.JwtInterceptor;
import org.wolvitor.dtos.CharacterSheet.SpellSlotsDTO;
import org.wolvitor.dtos.CharacterSheet.SpellbookClassDTO;
import org.wolvitor.dtos.CharacterSheet.SpellbookDTO;
import org.wolvitor.dtos.CharacterSheet.SpellbookEntryDTO;
import org.wolvitor.dtos.CharacterSheet.SpellcastingValuesDTO;
import org.wolvitor.dtos.Spells.SpellDTO;
import org.wolvitor.enums.Ability;

import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(SpellbookController.class)
class SpellbookControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SpellbookService spellbookService;

    @MockitoBean
    private JwtInterceptor jwtInterceptor;

    @Test
    void theReadRouteServesTheWholeSpellbook() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(spellbook())).when(spellbookService).getSpellbook(1L, 7L, 5L);

        mockMvc.perform(get("/api/1/characters/7/spellbook").requestAttr(AuthContext.CURRENT_USER_ID, 5L))
                .andExpect(status().isOk())
                // The frontend hides the Spells buttons on this flag alone,
                // so it has to be serialized as `caster`, not `isCaster`.
                .andExpect(jsonPath("$.caster").value(true))
                .andExpect(jsonPath("$.slots.slotsByLevel", hasSize(9)))
                .andExpect(jsonPath("$.slots.slotsByLevel[0]").value(4))
                .andExpect(jsonPath("$.slots.pactSlots").value(2))
                .andExpect(jsonPath("$.classes[0].classId").value(10))
                .andExpect(jsonPath("$.classes[0].className").value("Wizard"))
                .andExpect(jsonPath("$.classes[0].spellcastingAbility").value("INT"))
                .andExpect(jsonPath("$.classes[0].spellcasting.saveDC").value(15))
                .andExpect(jsonPath("$.classes[0].preparedCantrips").value(3))
                .andExpect(jsonPath("$.classes[0].preparedSpells").value(6))
                .andExpect(jsonPath("$.prepared[0].spell.name").value("Fireball"))
                .andExpect(jsonPath("$.prepared[0].classId").value(10))
                .andExpect(jsonPath("$.prepared[0].prepared").value(true))
                .andExpect(jsonPath("$.available", hasSize(0)));
    }

    @Test
    void serviceErrorsPassThrough() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "nope")))
                .when(spellbookService).getSpellbook(1L, 7L, 6L);

        mockMvc.perform(get("/api/1/characters/7/spellbook").requestAttr(AuthContext.CURRENT_USER_ID, 6L))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("nope"));
    }

    private static SpellbookDTO spellbook() {
        SpellbookDTO book = new SpellbookDTO();
        book.setSlots(new SpellSlotsDTO(new int[]{4, 3, 2, 0, 0, 0, 0, 0, 0}, 2, 3));
        SpellbookClassDTO wizard = new SpellbookClassDTO();
        wizard.setClassId(10L);
        wizard.setClassName("Wizard");
        wizard.setSpellcastingAbility(Ability.INT);
        wizard.setSpellcasting(new SpellcastingValuesDTO(15, 7, true));
        wizard.setPreparedCantrips(3);
        wizard.setPreparedSpells(6);
        book.setClasses(List.of(wizard));
        SpellDTO fireball = new SpellDTO();
        fireball.setId(100L);
        fireball.setName("Fireball");
        fireball.setLevel(3);
        SpellbookEntryDTO entry = new SpellbookEntryDTO();
        entry.setSpell(fireball);
        entry.setClassId(10L);
        entry.setClassName("Wizard");
        entry.setPrepared(true);
        entry.setCastLevel(3);
        book.setPrepared(List.of(entry));
        book.setCaster(true);
        return book;
    }
}
