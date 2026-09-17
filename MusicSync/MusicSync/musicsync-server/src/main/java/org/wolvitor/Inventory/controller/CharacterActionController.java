package org.wolvitor.Inventory.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.wolvitor.Inventory.services.CharacterActionService;

@RestController
@RequestMapping("api")
@RequiredArgsConstructor
public class CharacterActionController {

    private final CharacterActionService characterActionService;

    @GetMapping("/{campaignId}/characters/{characterId}/actions")
    public ResponseEntity<?> listCharacterActions(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("characterId") Long characterId,
            @RequestParam("userId") Long userId) {
        return characterActionService.listCharacterActions(campaignId, userId, characterId);
    }
}
