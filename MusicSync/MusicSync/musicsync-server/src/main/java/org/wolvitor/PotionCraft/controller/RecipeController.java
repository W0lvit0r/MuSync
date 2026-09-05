package org.wolvitor.PotionCraft.controller;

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

    @GetMapping("/{campaignId}/recipes")
    public ResponseEntity<List<RecipeDTO>> getAllRecipes(
            @PathVariable("campaignId") Long campaignId,
            @RequestParam("userId") Long userId) {
        return ResponseEntity.ok().body(recipeService.getAllRecipes(campaignId, userId));
    }

    @PostMapping("/{campaignId}/recipes")
    public ResponseEntity<?> createRecipe(
            @PathVariable("campaignId") Long campaignId,
            @RequestParam("userId") Long userId,
            @RequestBody CreateRecipeRequestDTO request) {
        return recipeService.createRecipe(campaignId, userId, request);
    }
}
