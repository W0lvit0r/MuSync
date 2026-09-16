package org.wolvitor.Spells.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.wolvitor.Spells.importer.Open5eSpellImportService;
import org.wolvitor.Spells.services.SpellManagementService;
import org.wolvitor.dtos.Spells.SpellRequestDTO;
import org.wolvitor.enums.SpellSchool;

@RestController
@RequestMapping("api")
@RequiredArgsConstructor
public class SpellController {

    private final SpellManagementService spellManagementService;
    private final Open5eSpellImportService open5eSpellImportService;

    @GetMapping("/{campaignId}/spells")
    public ResponseEntity<?> searchSpells(
            @PathVariable("campaignId") Long campaignId,
            @RequestParam("userId") Long userId,
            @RequestParam(value = "name", required = false) String name,
            @RequestParam(value = "level", required = false) Integer level,
            @RequestParam(value = "school", required = false) SpellSchool school,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size) {
        return spellManagementService.searchSpells(campaignId, userId, name, level, school, page, size);
    }

    @GetMapping("/{campaignId}/spells/summary")
    public ResponseEntity<?> getSpellSummaries(
            @PathVariable("campaignId") Long campaignId,
            @RequestParam("userId") Long userId) {
        return spellManagementService.getSpellSummaries(campaignId, userId);
    }

    @PostMapping("/{campaignId}/spells")
    public ResponseEntity<?> createSpell(
            @PathVariable("campaignId") Long campaignId,
            @RequestParam("userId") Long userId,
            @RequestBody SpellRequestDTO request) {
        return spellManagementService.createSpell(campaignId, userId, request);
    }

    @PutMapping("/{campaignId}/spells/{spellId}")
    public ResponseEntity<?> updateSpell(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("spellId") Long spellId,
            @RequestParam("userId") Long userId,
            @RequestBody SpellRequestDTO request) {
        return spellManagementService.updateSpell(campaignId, userId, spellId, request);
    }

    @DeleteMapping("/{campaignId}/spells/{spellId}")
    public ResponseEntity<?> deleteSpell(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("spellId") Long spellId,
            @RequestParam("userId") Long userId) {
        return spellManagementService.deleteSpell(campaignId, userId, spellId);
    }

    @PostMapping("/spells/import")
    public ResponseEntity<?> importSrdSpells() {
        return open5eSpellImportService.importSrdSpells();
    }
}
