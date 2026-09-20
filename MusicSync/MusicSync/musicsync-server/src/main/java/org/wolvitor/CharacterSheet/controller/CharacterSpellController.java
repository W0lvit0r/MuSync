package org.wolvitor.CharacterSheet.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.wolvitor.CharacterSheet.services.CharacterSpellService;
import org.wolvitor.dtos.CharacterSheet.CharacterSpellPrepareRequestDTO;
import org.wolvitor.dtos.CharacterSheet.CharacterSpellRequestDTO;
import org.wolvitor.dtos.CharacterSheet.CharacterSpellUpdateRequestDTO;

@RestController
@RequestMapping("api")
@RequiredArgsConstructor
public class CharacterSpellController {

    private final CharacterSpellService characterSpellService;

    @GetMapping("/{campaignId}/characters/{characterId}/spells")
    public ResponseEntity<?> listCharacterSpells(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("characterId") Long characterId,
            @RequestParam("userId") Long userId) {
        return characterSpellService.listCharacterSpells(campaignId, characterId, userId);
    }

    @PostMapping("/{campaignId}/characters/{characterId}/spells")
    public ResponseEntity<?> addCharacterSpell(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("characterId") Long characterId,
            @RequestParam("userId") Long userId,
            @RequestBody CharacterSpellRequestDTO request) {
        return characterSpellService.addCharacterSpell(campaignId, characterId, userId, request);
    }

    @PatchMapping("/{campaignId}/characters/{characterId}/spells/{spellId}")
    public ResponseEntity<?> updateCharacterSpell(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("characterId") Long characterId,
            @PathVariable("spellId") Long spellId,
            @RequestParam("userId") Long userId,
            @RequestBody CharacterSpellUpdateRequestDTO request) {
        return characterSpellService.updateCharacterSpell(campaignId, characterId, spellId, userId, request);
    }

    // Idempotent upsert: creates the row (known=true, prepared=true) if
    // absent, or sets prepared=true if present -- so the frontend never has
    // to know which case it's in. Un-preparing stays on the existing PATCH
    // above with prepared=false; it never deletes.
    @PutMapping("/{campaignId}/characters/{characterId}/spells/{spellId}")
    public ResponseEntity<?> prepareCharacterSpell(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("characterId") Long characterId,
            @PathVariable("spellId") Long spellId,
            @RequestParam("userId") Long userId,
            @RequestBody CharacterSpellPrepareRequestDTO request) {
        return characterSpellService.prepareCharacterSpell(
                campaignId, characterId, spellId, userId, request.getClassId());
    }

    @DeleteMapping("/{campaignId}/characters/{characterId}/spells/{spellId}")
    public ResponseEntity<?> removeCharacterSpell(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("characterId") Long characterId,
            @PathVariable("spellId") Long spellId,
            @RequestParam("userId") Long userId) {
        return characterSpellService.removeCharacterSpell(campaignId, characterId, spellId, userId);
    }
}
