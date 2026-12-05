package org.wolvitor.PotionCraft.controller;

import org.springframework.http.HttpStatus;
import org.wolvitor.common.auth.CurrentUser;
import org.wolvitor.common.repos.CampaignRepository;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.wolvitor.PotionCraft.services.RecipeService;
import org.wolvitor.dtos.PotionCraft.CreateRecipeRequestDTO;
import org.wolvitor.dtos.PotionCraft.RecipeDTO;

import java.util.List;

@RestController
@RequestMapping("api/potioncraft")
@RequiredArgsConstructor
public class RecipeController {

    private final RecipeService recipeService;
    private final CampaignRepository campaignRepository;

    @GetMapping("/{campaignId}/recipes")
    public ResponseEntity<List<RecipeDTO>> getAllRecipes(
            @PathVariable("campaignId") Long campaignId,
            @CurrentUser Long currentUserId,
            // Whose learning progress to include. Defaults to the caller; only
            // the DM may look at another player's (Brew Together panel).
            @RequestParam(value = "userId", required = false) Long playerId) {
        Long target = playerId == null ? currentUserId : playerId;
        if (!target.equals(currentUserId) && !campaignRepository.isOwner(campaignId, currentUserId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        return ResponseEntity.ok().body(recipeService.getAllRecipes(campaignId, target));
    }

    @PostMapping("/{campaignId}/recipes")
    public ResponseEntity<?> createRecipe(
            @PathVariable("campaignId") Long campaignId,
            @CurrentUser Long userId,
            @RequestBody CreateRecipeRequestDTO request) {
        return recipeService.createRecipe(campaignId, userId, request);
    }
}
