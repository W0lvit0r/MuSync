package org.wolvitor.CharacterSheet.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.wolvitor.CharacterSheet.services.SpellbookService;

// The one call a character sheet makes for its Spells tab. Separate from
// CharacterSpellController, which writes single rows: this is the
// aggregate read, and it has no write half.
@RestController
@RequestMapping("api")
@RequiredArgsConstructor
public class SpellbookController {

    private final SpellbookService spellbookService;

    @GetMapping("/{campaignId}/characters/{characterId}/spellbook")
    public ResponseEntity<?> getSpellbook(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("characterId") Long characterId,
            @RequestParam("userId") Long userId) {
        return spellbookService.getSpellbook(campaignId, characterId, userId);
    }
}
