package org.wolvitor.CharacterSheet.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.wolvitor.CharacterSheet.services.CharacterConditionService;

@RestController
@RequestMapping("api")
@RequiredArgsConstructor
public class CharacterConditionController {

    private final CharacterConditionService characterConditionService;

    @GetMapping("/{campaignId}/characters/{characterId}/conditions")
    public ResponseEntity<?> listCharacterConditions(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("characterId") Long characterId,
            @RequestParam("userId") Long userId) {
        return characterConditionService.listCharacterConditions(campaignId, userId, characterId);
    }
}
