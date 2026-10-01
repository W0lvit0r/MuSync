package org.wolvitor.CharacterSheet.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.wolvitor.CharacterSheet.services.CharacterCatalogService;

@RestController
@RequestMapping("api")
@RequiredArgsConstructor
public class CharacterEditorController {

    private final CharacterCatalogService characterCatalogService;

    @GetMapping("/{campaignId}/character-catalog")
    public ResponseEntity<?> catalog(@PathVariable("campaignId") Long campaignId,
                                     @RequestParam("userId") Long userId) {
        return characterCatalogService.catalog(campaignId, userId);
    }
}
