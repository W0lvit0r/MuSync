package org.wolvitor.Inventory.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.wolvitor.Inventory.services.CatalogService;
import org.wolvitor.common.JwtInterceptor;
import org.wolvitor.dtos.Inventory.CreateCatalogItemRequestDTO;
import org.wolvitor.dtos.common.CatalogItemDTO;
import org.wolvitor.enums.ItemCategory;
import org.wolvitor.enums.ItemType;
import org.wolvitor.enums.Rarity;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CatalogController.class)
class CatalogControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private CatalogService catalogService;

    @MockitoBean
    private JwtInterceptor jwtInterceptor;

    @Test
    void getCatalogReturnsItems() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        CatalogItemDTO sword = new CatalogItemDTO(1L, "Longsword", "A basic steel longsword.", ItemType.GEAR, Rarity.COMMON, 3.0);
        when(catalogService.listCatalog(eq(1L), isNull(), isNull())).thenReturn(List.of(sword));

        mockMvc.perform(get("/api/1/catalog").param("userId", "99"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Longsword"));
    }

    @Test
    void getCatalogReturns400WhenUserIdMissing() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);

        mockMvc.perform(get("/api/1/catalog"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getCatalogPassesCategoryAndItemTypeFilters() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        CatalogItemDTO herb = new CatalogItemDTO(2L, "Herb", null, ItemType.INGREDIENTS, Rarity.COMMON, 0.1);
        when(catalogService.listCatalog(1L, ItemCategory.GENERAL_ITEM, ItemType.INGREDIENTS)).thenReturn(List.of(herb));

        mockMvc.perform(get("/api/1/catalog")
                        .param("userId", "99")
                        .param("category", "GENERAL_ITEM")
                        .param("itemType", "INGREDIENTS"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].category").value("GENERAL_ITEM"))
                .andExpect(jsonPath("$[0].itemType").value("INGREDIENTS"))
                .andExpect(jsonPath("$[0].rarity").value("COMMON"));
    }

    @Test
    void postCatalogCreatesItem() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        CatalogItemDTO created = new CatalogItemDTO(5L, "Homebrew Blade", "A custom sword.", ItemType.GEAR, Rarity.RARE, 4.0);
        created.setCampaignId(1L);
        doReturn(ResponseEntity.ok(created)).when(catalogService).createCatalogItem(eq(1L), eq(99L), any(CreateCatalogItemRequestDTO.class));

        CreateCatalogItemRequestDTO request = new CreateCatalogItemRequestDTO("Homebrew Blade", "A custom sword.", ItemType.GEAR, Rarity.RARE, 4.0);

        mockMvc.perform(post("/api/1/catalog")
                        .param("userId", "99")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Homebrew Blade"))
                .andExpect(jsonPath("$.campaignId").value(1));
    }

    @Test
    void postCatalogReturnsForbiddenFromService() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.FORBIDDEN).body(java.util.Map.of("message", "only the campaign's DM can create catalog items")))
                .when(catalogService).createCatalogItem(eq(1L), eq(5L), any(CreateCatalogItemRequestDTO.class));

        CreateCatalogItemRequestDTO request = new CreateCatalogItemRequestDTO("Homebrew Blade", null, ItemType.GEAR, null, null);

        mockMvc.perform(post("/api/1/catalog")
                        .param("userId", "5")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }
}
