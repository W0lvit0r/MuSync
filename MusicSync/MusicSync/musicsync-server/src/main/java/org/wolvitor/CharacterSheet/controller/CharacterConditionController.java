package org.wolvitor.CharacterSheet.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.wolvitor.CharacterSheet.services.CharacterConditionService;
import org.wolvitor.CharacterSheet.services.ConditionDefinitionService;
import org.wolvitor.dtos.CharacterSheet.ConditionDefinitionDTO;

import java.util.List;

@RestController
@RequestMapping("api")
@RequiredArgsConstructor
public class CharacterConditionController {

    private final CharacterConditionService characterConditionService;
    private final ConditionDefinitionService conditionDefinitionService;

    @GetMapping("/conditions")
    public ResponseEntity<List<ConditionDefinitionDTO>> getConditionDefinitions() {
        return ResponseEntity.ok(conditionDefinitionService.getDefinitions());
    }

    @GetMapping("/{campaignId}/characters/{characterId}/conditions")
    public ResponseEntity<?> listCharacterConditions(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("characterId") Long characterId,
            @RequestParam("userId") Long userId) {
        return characterConditionService.listCharacterConditions(campaignId, userId, characterId);
    }

    @PutMapping("/{campaignId}/characters/{characterId}/conditions/{condition}")
    public ResponseEntity<?> applyCondition(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("characterId") Long characterId,
            @PathVariable("condition") String condition,
            @RequestParam("userId") Long userId) {
        return characterConditionService.setCondition(campaignId, userId, characterId, condition, true);
    }

    @DeleteMapping("/{campaignId}/characters/{characterId}/conditions/{condition}")
    public ResponseEntity<?> unapplyCondition(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("characterId") Long characterId,
            @PathVariable("condition") String condition,
            @RequestParam("userId") Long userId) {
        return characterConditionService.setCondition(campaignId, userId, characterId, condition, false);
    }
}
