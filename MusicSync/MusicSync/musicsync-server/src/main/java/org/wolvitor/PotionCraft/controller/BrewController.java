package org.wolvitor.PotionCraft.controller;

import org.wolvitor.common.auth.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.wolvitor.PotionCraft.services.BrewService;
import org.wolvitor.dtos.PotionCraft.BrewRollRequestDTO;

@RestController
@RequestMapping("api/potioncraft")
@RequiredArgsConstructor
public class BrewController {

    private final BrewService brewService;

    @PostMapping("/{campaignId}/recipes/{recipeId}/brew/start")
    public ResponseEntity<?> start(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("recipeId") Long recipeId,
            @CurrentUser Long userId) {
        return brewService.start(campaignId, recipeId, userId);
    }

    @PostMapping("/{campaignId}/brew/{sessionId}/roll")
    public ResponseEntity<?> roll(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("sessionId") Long sessionId,
            @CurrentUser Long userId,
            @RequestBody BrewRollRequestDTO request) {
        return brewService.roll(campaignId, sessionId, userId, request);
    }

    @PostMapping("/{campaignId}/brew/{sessionId}/abort")
    public ResponseEntity<?> abort(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("sessionId") Long sessionId,
            @CurrentUser Long userId) {
        return brewService.abort(campaignId, sessionId, userId);
    }
}
