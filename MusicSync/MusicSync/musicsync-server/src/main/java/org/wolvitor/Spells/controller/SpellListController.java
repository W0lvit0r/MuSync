package org.wolvitor.Spells.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.wolvitor.Spells.services.SpellListManagementService;
import org.wolvitor.dtos.Spells.SpellListClassesRequestDTO;
import org.wolvitor.dtos.Spells.SpellListRequestDTO;
import org.wolvitor.dtos.Spells.SpellListSpellsRequestDTO;

@RestController
@RequestMapping("api")
@RequiredArgsConstructor
public class SpellListController {

    private final SpellListManagementService spellListManagementService;

    @GetMapping("/{campaignId}/spelllists")
    public ResponseEntity<?> listSpellLists(
            @PathVariable("campaignId") Long campaignId,
            @RequestParam("userId") Long userId) {
        return spellListManagementService.listSpellLists(campaignId, userId);
    }

    @GetMapping("/{campaignId}/spelllists/{listId}")
    public ResponseEntity<?> getSpellList(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("listId") Long listId,
            @RequestParam("userId") Long userId) {
        return spellListManagementService.getSpellList(campaignId, userId, listId);
    }

    @PostMapping("/{campaignId}/spelllists")
    public ResponseEntity<?> createSpellList(
            @PathVariable("campaignId") Long campaignId,
            @RequestParam("userId") Long userId,
            @RequestBody SpellListRequestDTO request) {
        return spellListManagementService.createSpellList(campaignId, userId, request);
    }

    @PutMapping("/{campaignId}/spelllists/{listId}")
    public ResponseEntity<?> renameSpellList(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("listId") Long listId,
            @RequestParam("userId") Long userId,
            @RequestBody SpellListRequestDTO request) {
        return spellListManagementService.renameSpellList(campaignId, userId, listId, request);
    }

    @DeleteMapping("/{campaignId}/spelllists/{listId}")
    public ResponseEntity<?> deleteSpellList(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("listId") Long listId,
            @RequestParam("userId") Long userId) {
        return spellListManagementService.deleteSpellList(campaignId, userId, listId);
    }

    @PutMapping("/{campaignId}/spelllists/{listId}/classes")
    public ResponseEntity<?> setClasses(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("listId") Long listId,
            @RequestParam("userId") Long userId,
            @RequestBody SpellListClassesRequestDTO request) {
        return spellListManagementService.setClasses(campaignId, userId, listId, request);
    }

    @PutMapping("/{campaignId}/spelllists/{listId}/spells")
    public ResponseEntity<?> setSpells(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("listId") Long listId,
            @RequestParam("userId") Long userId,
            @RequestBody SpellListSpellsRequestDTO request) {
        return spellListManagementService.setSpells(campaignId, userId, listId, request);
    }
}
