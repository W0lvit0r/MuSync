package org.wolvitor.Inventory.controller;

import org.wolvitor.common.auth.AuthContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.wolvitor.Inventory.services.CharacterActionService;
import org.wolvitor.common.JwtInterceptor;
import org.wolvitor.dtos.Classes.ActionDTO;
import org.wolvitor.dtos.Inventory.CharacterActionDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.ActionSourceType;
import org.wolvitor.enums.ActionType;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CharacterActionController.class)
class CharacterActionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CharacterActionService characterActionService;

    @MockitoBean
    private JwtInterceptor jwtInterceptor;

    @Test
    void listsTheCharactersItemActions() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        ActionDTO attack = new ActionDTO(210L, ActionType.ACTION, true, "Longsword", null, Ability.STR, 5, null, null, List.of());
        attack.setWeaponAttack(true);
        attack.setAttackModifier(1);
        CharacterActionDTO row = new CharacterActionDTO();
        row.setSourceType(ActionSourceType.ITEM);
        row.setInventoryEntryId(30L);
        row.setCatalogItemId(20L);
        row.setItemName("Longsword");
        row.setAction(attack);
        doReturn(ResponseEntity.ok(List.of(row)))
                .when(characterActionService).listCharacterActions(1L, 5L, 7L);

        mockMvc.perform(get("/api/1/characters/7/actions").requestAttr(AuthContext.CURRENT_USER_ID, 5L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].sourceType").value("ITEM"))
                .andExpect(jsonPath("$[0].inventoryEntryId").value(30))
                .andExpect(jsonPath("$[0].catalogItemId").value(20))
                .andExpect(jsonPath("$[0].itemName").value("Longsword"))
                .andExpect(jsonPath("$[0].action.isAttack").value(true))
                .andExpect(jsonPath("$[0].action.weaponAttack").value(true))
                .andExpect(jsonPath("$[0].action.attackModifier").value(1))
                .andExpect(jsonPath("$[0].action.range").value(5));
    }

    @Test
    void serviceErrorsPassThrough() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "nope")))
                .when(characterActionService).listCharacterActions(1L, 6L, 7L);

        mockMvc.perform(get("/api/1/characters/7/actions").requestAttr(AuthContext.CURRENT_USER_ID, 6L))
                .andExpect(status().isForbidden());
    }
}
