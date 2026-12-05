package org.wolvitor.PotionCraft.controller;

import org.wolvitor.common.auth.AuthContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.wolvitor.PotionCraft.services.PlayerIngredientService;
import org.wolvitor.common.JwtInterceptor;
import org.wolvitor.dtos.common.CatalogItemDTO;
import org.wolvitor.dtos.PotionCraft.PlayerIngredientDTO;
import org.wolvitor.enums.ItemType;
import org.wolvitor.enums.Rarity;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PlayerIngredientController.class)
class PlayerIngredientControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PlayerIngredientService playerIngredientService;

    @MockitoBean
    private JwtInterceptor jwtInterceptor;

    @Test
    void getIngredientHoldingsReturnsHoldingsForCallingUser() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);

        CatalogItemDTO herb = new CatalogItemDTO(1L, "Sunpetal Herb", "A common healing herb.", ItemType.INGREDIENTS, Rarity.COMMON, 0.1);
        PlayerIngredientDTO holding = new PlayerIngredientDTO(herb, 5);

        when(playerIngredientService.getIngredientHoldings(eq(5L), eq(1L))).thenReturn(List.of(holding));

        mockMvc.perform(get("/api/potioncraft/5/ingredients").requestAttr(AuthContext.CURRENT_USER_ID, 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].catalogItem.name").value("Sunpetal Herb"))
                .andExpect(jsonPath("$[0].catalogItem.itemType").value("INGREDIENTS"))
                .andExpect(jsonPath("$[0].quantity").value(5));
    }

    @Test
    void getIngredientHoldingsReturnsEmptyListWhenNoneHeld() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        when(playerIngredientService.getIngredientHoldings(eq(5L), eq(1L))).thenReturn(List.of());

        mockMvc.perform(get("/api/potioncraft/5/ingredients").requestAttr(AuthContext.CURRENT_USER_ID, 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void getIngredientHoldingsReturns401WhenNoAuthenticatedUser() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);

        mockMvc.perform(get("/api/potioncraft/5/ingredients"))
                .andExpect(status().isUnauthorized());
    }
}
