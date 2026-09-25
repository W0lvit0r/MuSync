package org.wolvitor.CharacterSheet.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.wolvitor.CharacterSheet.services.CharacterUseStateService;
import org.wolvitor.dtos.CharacterSheet.RestRequestDTO;
import org.wolvitor.dtos.CharacterSheet.UseStateRequestDTO;

@RestController
@RequestMapping("api")
@RequiredArgsConstructor
public class CharacterUseStateController {

    private final CharacterUseStateService characterUseStateService;

    // Idempotent upsert: creates the counter row if absent, or sets its used
    // count if present -- used:0 keeps the row at 0, it never deletes it.
    @PutMapping("/{campaignId}/characters/{characterId}/use-state")
    public ResponseEntity<?> setUseState(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("characterId") Long characterId,
            @RequestParam("userId") Long userId,
            @RequestBody UseStateRequestDTO request) {
        return characterUseStateService.setUseState(campaignId, userId, characterId, request);
    }

    @PostMapping("/{campaignId}/characters/{characterId}/rest")
    public ResponseEntity<?> rest(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("characterId") Long characterId,
            @RequestParam("userId") Long userId,
            @RequestBody RestRequestDTO request) {
        return characterUseStateService.rest(campaignId, userId, characterId, request);
    }
}
