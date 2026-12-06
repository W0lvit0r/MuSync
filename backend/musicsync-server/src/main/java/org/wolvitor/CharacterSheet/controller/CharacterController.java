package org.wolvitor.CharacterSheet.controller;

import org.wolvitor.common.auth.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.wolvitor.CharacterSheet.services.CharacterService;

@RestController
@RequestMapping("api")
@RequiredArgsConstructor
public class CharacterController {

    private final CharacterService characterService;

    @GetMapping("/{campaignId}/characters")
    public ResponseEntity<?> getCharacters(
            @PathVariable("campaignId") Long campaignId,
            @CurrentUser Long userId) {
        return characterService.getCharacters(campaignId, userId);
    }

    @PostMapping("/{campaignId}/characters")
    public ResponseEntity<?> importCharacter(
            @PathVariable("campaignId") Long campaignId,
            @CurrentUser Long userId,
            @RequestParam("file") MultipartFile file) {
        return characterService.importCharacter(campaignId, userId, file);
    }
}
