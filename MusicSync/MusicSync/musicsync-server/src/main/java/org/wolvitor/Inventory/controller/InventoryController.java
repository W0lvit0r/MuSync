package org.wolvitor.Inventory.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.wolvitor.Inventory.services.InventoryService;
import org.wolvitor.dtos.Inventory.AddInventoryItemRequestDTO;
import org.wolvitor.dtos.Inventory.RemoveInventoryItemRequestDTO;

@RestController
@RequestMapping("api")
@RequiredArgsConstructor
public class InventoryController {

    private final InventoryService inventoryService;

    @GetMapping("/{campaignId}/inventory/{targetUserId}")
    public ResponseEntity<?> getInventory(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("targetUserId") Long targetUserId,
            @RequestParam("userId") Long userId) {
        return inventoryService.getInventory(campaignId, targetUserId, userId);
    }

    @PostMapping("/{campaignId}/inventory/{targetUserId}/items")
    public ResponseEntity<?> addItem(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("targetUserId") Long targetUserId,
            @RequestParam("userId") Long userId,
            @RequestBody AddInventoryItemRequestDTO request) {
        return inventoryService.addItem(campaignId, targetUserId, userId, request);
    }

    @PostMapping("/{campaignId}/inventory/{targetUserId}/items/remove")
    public ResponseEntity<?> removeItem(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("targetUserId") Long targetUserId,
            @RequestParam("userId") Long userId,
            @RequestBody RemoveInventoryItemRequestDTO request) {
        return inventoryService.removeItem(campaignId, targetUserId, userId, request);
    }

    @PutMapping("/{campaignId}/inventory/{targetUserId}/items/{catalogItemId}")
    public ResponseEntity<?> moveToParty(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("targetUserId") Long targetUserId,
            @PathVariable("catalogItemId") Long catalogItemId,
            @RequestParam("userId") Long userId,
            @RequestBody org.wolvitor.dtos.Inventory.MoveToPartyRequestDTO request) {
        return inventoryService.moveToParty(campaignId, targetUserId, userId, catalogItemId, request);
    }
}
