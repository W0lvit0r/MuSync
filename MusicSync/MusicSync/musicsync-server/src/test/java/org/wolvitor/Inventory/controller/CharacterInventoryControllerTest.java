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
import org.wolvitor.Inventory.services.CharacterInventoryService;
import org.wolvitor.common.JwtInterceptor;
import org.wolvitor.dtos.Inventory.AddInventoryItemRequestDTO;
import org.wolvitor.dtos.Inventory.AttunementRequestDTO;
import org.wolvitor.dtos.Inventory.InventoryCharacterDTO;
import org.wolvitor.dtos.Inventory.InventoryItemDTO;
import org.wolvitor.dtos.Inventory.InventoryQuantityRequestDTO;
import org.wolvitor.dtos.common.CatalogItemDTO;
import org.wolvitor.enums.ItemType;
import org.wolvitor.enums.Rarity;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CharacterInventoryController.class)
class CharacterInventoryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CharacterInventoryService characterInventoryService;

    @MockitoBean
    private JwtInterceptor jwtInterceptor;

    private static List<InventoryItemDTO> inventory() {
        InventoryItemDTO torches = new InventoryItemDTO();
        torches.setId(30L);
        torches.setCampaignId(1L);
        torches.setUserId(5L);
        torches.setCharacterId(7L);
        torches.setQuantity(5);
        torches.setAttuned(false);
        torches.setCatalogItem(new CatalogItemDTO(20L, "Torch", null, ItemType.GEAR, Rarity.COMMON, 1.0));
        return List.of(torches);
    }

    @Test
    void listsTheCharacterPicker() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(List.of(new InventoryCharacterDTO(7L, "Ivy", 5L, "Owner"))))
                .when(characterInventoryService).listInventoryCharacters(1L, 99L);

        mockMvc.perform(get("/api/1/inventory/characters").requestAttr(AuthContext.CURRENT_USER_ID, 99L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].characterId").value(7))
                .andExpect(jsonPath("$[0].name").value("Ivy"))
                .andExpect(jsonPath("$[0].ownerId").value(5))
                .andExpect(jsonPath("$[0].ownerName").value("Owner"));
    }

    @Test
    void getsACharactersInventory() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(inventory())).when(characterInventoryService).getCharacterInventory(1L, 5L, 7L);

        mockMvc.perform(get("/api/1/characters/7/inventory").requestAttr(AuthContext.CURRENT_USER_ID, 5L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(30))
                .andExpect(jsonPath("$[0].characterId").value(7))
                .andExpect(jsonPath("$[0].attuned").value(false))
                .andExpect(jsonPath("$[0].catalogItem.name").value("Torch"));
    }

    @Test
    void addsRemovesAndMovesItems() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(inventory()))
                .when(characterInventoryService).addItem(eq(1L), eq(5L), eq(7L), any(AddInventoryItemRequestDTO.class));
        doReturn(ResponseEntity.ok(inventory()))
                .when(characterInventoryService).removeItem(eq(1L), eq(99L), eq(7L), eq(30L), any(InventoryQuantityRequestDTO.class));
        doReturn(ResponseEntity.ok(inventory()))
                .when(characterInventoryService).moveToParty(eq(1L), eq(5L), eq(7L), eq(30L), any(InventoryQuantityRequestDTO.class));

        mockMvc.perform(post("/api/1/characters/7/inventory").requestAttr(AuthContext.CURRENT_USER_ID, 5L)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"catalogItemId\":20,\"quantity\":2}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/1/characters/7/inventory/30/remove").requestAttr(AuthContext.CURRENT_USER_ID, 99L)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"quantity\":1}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/1/characters/7/inventory/30/move-to-party").requestAttr(AuthContext.CURRENT_USER_ID, 5L)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"quantity\":3}"))
                .andExpect(status().isOk());

        ArgumentCaptor<AddInventoryItemRequestDTO> added = ArgumentCaptor.forClass(AddInventoryItemRequestDTO.class);
        verify(characterInventoryService).addItem(eq(1L), eq(5L), eq(7L), added.capture());
        assertThat(added.getValue().getCatalogItemId()).isEqualTo(20L);
        assertThat(added.getValue().getQuantity()).isEqualTo(2);
        ArgumentCaptor<InventoryQuantityRequestDTO> moved = ArgumentCaptor.forClass(InventoryQuantityRequestDTO.class);
        verify(characterInventoryService).moveToParty(eq(1L), eq(5L), eq(7L), eq(30L), moved.capture());
        assertThat(moved.getValue().getQuantity()).isEqualTo(3);
    }

    @Test
    void getsThePartyInventory() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(List.of())).when(characterInventoryService).getPartyInventory(1L, 6L);

        mockMvc.perform(get("/api/1/party-inventory").requestAttr(AuthContext.CURRENT_USER_ID, 6L))
                .andExpect(status().isOk());
    }

    @Test
    void serviceErrorsPassThrough() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "nope")))
                .when(characterInventoryService).getCharacterInventory(1L, 6L, 7L);

        mockMvc.perform(get("/api/1/characters/7/inventory").requestAttr(AuthContext.CURRENT_USER_ID, 6L))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("nope"));
    }

    @Test
    void setsAttunement() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "A character can be attuned to at most 3 items.")))
                .when(characterInventoryService).setAttunement(eq(1L), eq(5L), eq(7L), eq(31L), any(AttunementRequestDTO.class));

        mockMvc.perform(put("/api/1/characters/7/inventory/31/attunement").requestAttr(AuthContext.CURRENT_USER_ID, 5L)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"attuned\":true}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("A character can be attuned to at most 3 items."));

        ArgumentCaptor<AttunementRequestDTO> captor = ArgumentCaptor.forClass(AttunementRequestDTO.class);
        verify(characterInventoryService).setAttunement(eq(1L), eq(5L), eq(7L), eq(31L), captor.capture());
        assertThat(captor.getValue().getAttuned()).isTrue();
    }

    @Test
    void theOldUserBasedRoutesAreGone() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);

        mockMvc.perform(get("/api/1/inventory/5").requestAttr(AuthContext.CURRENT_USER_ID, 5L))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/1/inventory/5/items/20").requestAttr(AuthContext.CURRENT_USER_ID, 5L)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"quantity\":1}"))
                .andExpect(status().isNotFound());
    }
}
