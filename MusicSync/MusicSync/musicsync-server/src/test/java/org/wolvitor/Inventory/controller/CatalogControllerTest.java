package org.wolvitor.Inventory.controller;

import org.wolvitor.common.auth.AuthContext;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.wolvitor.Inventory.services.CatalogService;
import org.wolvitor.common.JwtInterceptor;
import org.wolvitor.dtos.Inventory.CatalogItemRequestDTO;
import org.wolvitor.dtos.common.CatalogItemDTO;
import org.wolvitor.enums.ItemCategory;
import org.wolvitor.enums.ItemType;
import org.wolvitor.enums.Rarity;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CatalogController.class)
class CatalogControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CatalogService catalogService;

    @MockitoBean
    private JwtInterceptor jwtInterceptor;

    private CatalogItemDTO potion() {
        CatalogItemDTO dto = new CatalogItemDTO(10L, "Potion", "Heals.", ItemType.MAGIC_ITEMS, Rarity.COMMON, 0.5);
        dto.setCampaignId(1L);
        dto.setValue(new BigDecimal("50.00"));
        dto.setAttunable(true);
        return dto;
    }

    @Test
    void getCatalogReturnsItems() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        when(catalogService.listCatalog(eq(1L), isNull(), isNull())).thenReturn(List.of(potion()));

        mockMvc.perform(get("/api/1/catalog").requestAttr(AuthContext.CURRENT_USER_ID, 99L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Potion"))
                .andExpect(jsonPath("$[0].isAttunable").value(true));
    }

    @Test
    void getCatalogPassesCategoryAndItemTypeFilters() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        when(catalogService.listCatalog(1L, ItemCategory.GENERAL_ITEM, ItemType.MAGIC_ITEMS)).thenReturn(List.of(potion()));

        mockMvc.perform(get("/api/1/catalog")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .param("category", "GENERAL_ITEM")
                        .param("itemType", "MAGIC_ITEMS"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].category").value("GENERAL_ITEM"))
                .andExpect(jsonPath("$[0].itemType").value("MAGIC_ITEMS"))
                .andExpect(jsonPath("$[0].rarity").value("COMMON"));
    }

    @Test
    void getCatalogReturns401WhenNoAuthenticatedUser() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);

        mockMvc.perform(get("/api/1/catalog")).andExpect(status().isUnauthorized());
    }

    @Test
    void getOneItem() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(potion())).when(catalogService).getCatalogItem(1L, 5L, 10L);

        mockMvc.perform(get("/api/1/catalog/10").requestAttr(AuthContext.CURRENT_USER_ID, 5L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.value").value(50.00))
                .andExpect(jsonPath("$.armor").doesNotExist());
    }

    @Test
    void postCreatesAnItemAndPassesTheParsedRequest() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.CREATED).body(potion()))
                .when(catalogService).createCatalogItem(eq(1L), eq(99L), any(CatalogItemRequestDTO.class));

        mockMvc.perform(post("/api/1/catalog")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Hide of the Bear\",\"category\":\"ARMOR\",\"rarity\":\"RARE\"," +
                                "\"isAttunable\":true,\"armor\":{\"baseArmorId\":3,\"baseAC\":13,\"ability\":null}}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Potion"));

        ArgumentCaptor<CatalogItemRequestDTO> captor = ArgumentCaptor.forClass(CatalogItemRequestDTO.class);
        verify(catalogService).createCatalogItem(eq(1L), eq(99L), captor.capture());
        CatalogItemRequestDTO request = captor.getValue();
        assertThat(request.getCategory()).isEqualTo(ItemCategory.ARMOR);
        assertThat(request.getAttunable()).isTrue();
        assertThat(request.getDescription()).isNull();
        assertThat(request.getArmor().getBaseArmorId()).isEqualTo(3L);
        assertThat(request.getArmor().getBaseAC()).isEqualTo(13);
        assertThat(request.getArmor().getAbility()).isEmpty();
        assertThat(request.getArmor().getMaxAbilityBonus()).isNull();
    }

    @Test
    void putUpdatesAnItem() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(potion()))
                .when(catalogService).updateCatalogItem(eq(1L), eq(99L), eq(10L), any(CatalogItemRequestDTO.class));

        mockMvc.perform(put("/api/1/catalog/10")
                        .requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\":null,\"value\":\"12.50\"}"))
                .andExpect(status().isOk());

        ArgumentCaptor<CatalogItemRequestDTO> captor = ArgumentCaptor.forClass(CatalogItemRequestDTO.class);
        verify(catalogService).updateCatalogItem(eq(1L), eq(99L), eq(10L), captor.capture());
        assertThat(captor.getValue().getDescription()).isEmpty();
        assertThat(captor.getValue().getValue()).hasValueSatisfying(v -> assertThat(v).isEqualByComparingTo("12.50"));
        assertThat(captor.getValue().getName()).isNull();
    }

    @Test
    void deleteRemovesAnItem() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok().build()).when(catalogService).deleteCatalogItem(1L, 99L, 10L);

        mockMvc.perform(delete("/api/1/catalog/10").requestAttr(AuthContext.CURRENT_USER_ID, 99L))
                .andExpect(status().isOk());
    }

    @Test
    void serviceErrorsArePassedThrough() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "still used")))
                .when(catalogService).deleteCatalogItem(1L, 99L, 10L);
        doReturn(ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "nope")))
                .when(catalogService).updateCatalogItem(eq(1L), eq(5L), eq(10L), any(CatalogItemRequestDTO.class));

        mockMvc.perform(delete("/api/1/catalog/10").requestAttr(AuthContext.CURRENT_USER_ID, 99L))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("still used"));
        mockMvc.perform(put("/api/1/catalog/10").requestAttr(AuthContext.CURRENT_USER_ID, 5L)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
    }
}
