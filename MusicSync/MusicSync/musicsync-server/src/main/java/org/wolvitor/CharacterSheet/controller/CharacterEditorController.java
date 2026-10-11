package org.wolvitor.CharacterSheet.controller;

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
import org.wolvitor.CharacterSheet.services.CharacterCatalogService;
import org.wolvitor.CharacterSheet.services.CharacterEditorService;
import org.wolvitor.dtos.CharacterSheet.CharacterDraftDTO;

@RestController
@RequestMapping("api")
@RequiredArgsConstructor
public class CharacterEditorController {

    private final CharacterCatalogService characterCatalogService;
    private final CharacterEditorService characterEditorService;

    @PostMapping("/{campaignId}/characters/native")
    public ResponseEntity<?> create(@PathVariable("campaignId") Long campaignId, @RequestParam("userId") Long userId,
                                    @RequestBody CharacterDraftDTO draft) {
        return characterEditorService.create(campaignId, userId, draft);
    }

    @GetMapping("/{campaignId}/character-catalog")
    public ResponseEntity<?> catalog(@PathVariable("campaignId") Long campaignId,
                                     @RequestParam("userId") Long userId) {
        return characterCatalogService.catalog(campaignId, userId);
    }

    @GetMapping("/{campaignId}/character-catalog/spells")
    public ResponseEntity<?> catalogSpells(@PathVariable("campaignId") Long campaignId,
                                           @RequestParam("userId") Long userId) {
        return characterCatalogService.spells(campaignId, userId);
    }

    @GetMapping("/{campaignId}/character-catalog/spells/{spellId}")
    public ResponseEntity<?> catalogSpell(@PathVariable("campaignId") Long campaignId,
                                          @PathVariable("spellId") Long spellId,
                                          @RequestParam("userId") Long userId) {
        return characterCatalogService.spell(campaignId, userId, spellId);
    }

    @GetMapping("/{campaignId}/characters/{characterId}/editor")
    public ResponseEntity<?> getForEdit(@PathVariable("campaignId") Long campaignId,
                                        @PathVariable("characterId") Long characterId,
                                        @RequestParam("userId") Long userId) {
        return characterEditorService.getForEdit(campaignId, userId, characterId);
    }

    @PutMapping("/{campaignId}/characters/{characterId}")
    public ResponseEntity<?> update(@PathVariable("campaignId") Long campaignId,
                                    @PathVariable("characterId") Long characterId,
                                    @RequestParam("userId") Long userId, @RequestBody CharacterDraftDTO draft) {
        return characterEditorService.update(campaignId, userId, characterId, draft);
    }

    @DeleteMapping("/{campaignId}/characters/{characterId}/adjustments/{kind}/{modificationId}")
    public ResponseEntity<?> deleteAdjustment(@PathVariable("campaignId") Long campaignId,
                                              @PathVariable("characterId") Long characterId,
                                              @PathVariable("kind") String kind,
                                              @PathVariable("modificationId") Long modificationId,
                                              @RequestParam("userId") Long userId) {
        return characterEditorService.deleteAdjustment(campaignId, userId, characterId, kind, modificationId);
    }
}
