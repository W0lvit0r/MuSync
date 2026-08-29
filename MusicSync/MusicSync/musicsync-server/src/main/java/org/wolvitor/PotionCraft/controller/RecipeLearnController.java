package org.wolvitor.PotionCraft.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.wolvitor.PotionCraft.services.RecipeLearnService;
import org.wolvitor.dtos.PotionCraft.LearnRequestDTO;

@RestController
@RequestMapping("api/potioncraft")
@RequiredArgsConstructor
public class RecipeLearnController {

    private final RecipeLearnService recipeLearnService;

    @PostMapping("/{campaignId}/recipes/{recipeId}/learn")
    public ResponseEntity<?> learn(
            @PathVariable("campaignId") Long campaignId,
            @PathVariable("recipeId") Long recipeId,
            @RequestParam("userId") Long userId,
            @RequestBody LearnRequestDTO request) {
        return recipeLearnService.learn(campaignId, recipeId, userId, request);
    }
}
