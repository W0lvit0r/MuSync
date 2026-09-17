package org.wolvitor.Inventory.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.wolvitor.Inventory.services.CharacterInventoryService;
import org.wolvitor.dtos.Inventory.AddInventoryItemRequestDTO;
import org.wolvitor.dtos.Inventory.AttunementRequestDTO;
import org.wolvitor.dtos.Inventory.InventoryQuantityRequestDTO;

// Character inventories and the Party Inventory (MUSYNC-226). Replaces the
// old user-based /inventory/{targetUserId} routes.
@RestController
@RequestMapping("api")
@RequiredArgsConstructor
public class CharacterInventoryController {

    private final CharacterInventoryService characterInventoryService;

    @GetMapping("/{campaignId}/inventory/characters")
    public ResponseEntity<?> listInventoryCharacters(
            @PathVariable("campaignId") Long campaignId,
            @RequestParam("userId") Long userId) {
        return characterInventoryService.listInventoryCharacters(campaignId, userId);
    }

    @GetMapping("/{campaignId}/characters/{characterId}/inventory")
    public ResponseEntity<?> getCharacterInventory(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("characterId") Long characterId,
            @RequestParam("userId") Long userId) {
        return characterInventoryService.getCharacterInventory(campaignId, userId, characterId);
    }

    @PostMapping("/{campaignId}/characters/{characterId}/inventory")
    public ResponseEntity<?> addItem(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("characterId") Long characterId,
            @RequestParam("userId") Long userId,
            @RequestBody AddInventoryItemRequestDTO request) {
        return characterInventoryService.addItem(campaignId, userId, characterId, request);
    }

    @PostMapping("/{campaignId}/characters/{characterId}/inventory/{entryId}/remove")
    public ResponseEntity<?> removeItem(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("characterId") Long characterId,
            @PathVariable("entryId") Long entryId,
            @RequestParam("userId") Long userId,
            @RequestBody InventoryQuantityRequestDTO request) {
        return characterInventoryService.removeItem(campaignId, userId, characterId, entryId, request);
    }

    @PostMapping("/{campaignId}/characters/{characterId}/inventory/{entryId}/move-to-party")
    public ResponseEntity<?> moveToParty(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("characterId") Long characterId,
            @PathVariable("entryId") Long entryId,
            @RequestParam("userId") Long userId,
            @RequestBody InventoryQuantityRequestDTO request) {
        return characterInventoryService.moveToParty(campaignId, userId, characterId, entryId, request);
    }

    @PutMapping("/{campaignId}/characters/{characterId}/inventory/{entryId}/attunement")
    public ResponseEntity<?> setAttunement(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("characterId") Long characterId,
            @PathVariable("entryId") Long entryId,
            @RequestParam("userId") Long userId,
            @RequestBody AttunementRequestDTO request) {
        return characterInventoryService.setAttunement(campaignId, userId, characterId, entryId, request);
    }

    @GetMapping("/{campaignId}/party-inventory")
    public ResponseEntity<?> getPartyInventory(
            @PathVariable("campaignId") Long campaignId,
            @RequestParam("userId") Long userId) {
        return characterInventoryService.getPartyInventory(campaignId, userId);
    }
}
