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
import org.wolvitor.Inventory.services.InventoryService;
import org.wolvitor.common.JwtInterceptor;
import org.wolvitor.dtos.Inventory.AddInventoryItemRequestDTO;
import org.wolvitor.dtos.Inventory.InventoryItemDTO;
import org.wolvitor.dtos.Inventory.RemoveInventoryItemRequestDTO;
import org.wolvitor.dtos.common.CatalogItemDTO;
import org.wolvitor.enums.ItemType;
import org.wolvitor.enums.Rarity;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(InventoryController.class)
class InventoryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private InventoryService inventoryService;

    @MockitoBean
    private JwtInterceptor jwtInterceptor;

    private InventoryItemDTO holding() {
        CatalogItemDTO sword = new CatalogItemDTO(1L, "Longsword", "A basic steel longsword.", ItemType.GEAR, Rarity.COMMON, 3.0);
        return new InventoryItemDTO(10L, 1L, 5L, sword, 2, null, false);
    }

    @Test
    void getInventoryReturnsItems() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(List.of(holding()))).when(inventoryService).getInventory(eq(1L), eq(5L), eq(99L));

        mockMvc.perform(get("/api/1/inventory/5").param("userId", "99"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].catalogItem.name").value("Longsword"))
                .andExpect(jsonPath("$[0].quantity").value(2));
    }

    @Test
    void getInventoryReturns400WhenUserIdMissing() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);

        mockMvc.perform(get("/api/1/inventory/5"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getInventoryReturnsForbiddenFromService() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "nope")))
                .when(inventoryService).getInventory(eq(1L), eq(5L), eq(7L));

        mockMvc.perform(get("/api/1/inventory/5").param("userId", "7"))
                .andExpect(status().isForbidden());
    }

    @Test
    void addItemCallsServiceAndReturnsResult() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(holding())).when(inventoryService)
                .addItem(eq(1L), eq(5L), eq(99L), any(AddInventoryItemRequestDTO.class));

        AddInventoryItemRequestDTO request = new AddInventoryItemRequestDTO(1L, 2);

        mockMvc.perform(post("/api/1/inventory/5/items")
                        .param("userId", "99")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value(2));
    }

    @Test
    void removeItemCallsServiceAndReturnsResult() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.ok(holding())).when(inventoryService)
                .removeItem(eq(1L), eq(5L), eq(99L), any(RemoveInventoryItemRequestDTO.class));

        RemoveInventoryItemRequestDTO request = new RemoveInventoryItemRequestDTO(1L, 1);

        mockMvc.perform(post("/api/1/inventory/5/items/remove")
                        .param("userId", "99")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());
    }

    @Test
    void moveToPartyCallsServiceAndReturnsResult() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        InventoryItemDTO partyHolding = holding();
        partyHolding.setUserId(0L);
        doReturn(ResponseEntity.ok(partyHolding)).when(inventoryService)
                .moveToParty(eq(1L), eq(5L), eq(5L), eq(1L), any(org.wolvitor.dtos.Inventory.MoveToPartyRequestDTO.class));

        org.wolvitor.dtos.Inventory.MoveToPartyRequestDTO request = new org.wolvitor.dtos.Inventory.MoveToPartyRequestDTO(2);

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/1/inventory/5/items/1")
                        .param("userId", "5")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(0));
    }

    @Test
    void moveToPartyReturnsForbiddenFromService() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "nope")))
                .when(inventoryService).moveToParty(eq(1L), eq(5L), eq(7L), eq(1L), any(org.wolvitor.dtos.Inventory.MoveToPartyRequestDTO.class));

        org.wolvitor.dtos.Inventory.MoveToPartyRequestDTO request = new org.wolvitor.dtos.Inventory.MoveToPartyRequestDTO(1);

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/1/inventory/5/items/1")
                        .param("userId", "7")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }
}
