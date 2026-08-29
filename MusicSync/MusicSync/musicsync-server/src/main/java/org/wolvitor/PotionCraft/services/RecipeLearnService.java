package org.wolvitor.PotionCraft.services;

import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.wolvitor.PotionCraft.entities.PlayerRecipeProgress;
import org.wolvitor.PotionCraft.entities.Recipe;
import org.wolvitor.PotionCraft.repos.PlayerRecipeProgressRepository;
import org.wolvitor.PotionCraft.repos.RecipeRepository;
import org.wolvitor.dtos.PotionCraft.LearnRequestDTO;
import org.wolvitor.dtos.PotionCraft.LearnResponseDTO;

import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class RecipeLearnService {

    private final RecipeRepository recipeRepository;
    private final PlayerRecipeProgressRepository playerRecipeProgressRepository;
    private final DiceRoller diceRoller;

    public ResponseEntity<?> learn(Long campaignId, Long recipeId, Long userId, LearnRequestDTO request) {
        if (request.getDie() == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "die is required"));
        }
        if (request.getBonus() == null || request.getBonus() < 0 || request.getBonus() > 5) {
            return ResponseEntity.badRequest().body(Map.of("message", "bonus must be between 0 and 5"));
        }

        Optional<Recipe> recipeOptional = recipeRepository.findById(recipeId);
        if (recipeOptional.isEmpty()
                || recipeOptional.get().getCampaign() == null
                || !recipeOptional.get().getCampaign().getId().equals(campaignId)) {
            return ResponseEntity.notFound().build();
        }
        Recipe recipe = recipeOptional.get();

        PlayerRecipeProgress progress = playerRecipeProgressRepository
                .findByCampaignIdAndUserIdAndRecipeId(campaignId, userId, recipeId)
                .orElseGet(() -> new PlayerRecipeProgress(null, campaignId, userId, recipeId, 0, false));

        if (Boolean.TRUE.equals(progress.getLearned())) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "recipe already learned"));
        }

        int roll = diceRoller.roll(request.getDie());
        int total = roll + request.getBonus();
        int currentAmount = progress.getLearnedAmount() != null ? progress.getLearnedAmount() : 0;
        int newLearnedAmount = currentAmount + total;
        boolean nowLearned = newLearnedAmount >= recipe.getDc();

        progress.setLearnedAmount(newLearnedAmount);
        progress.setLearned(nowLearned);

        try {
            playerRecipeProgressRepository.save(progress);
        } catch (DataIntegrityViolationException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "concurrent learn attempt, please retry"));
        }

        LearnResponseDTO response = new LearnResponseDTO(roll, total, newLearnedAmount, nowLearned);
        return ResponseEntity.ok(response);
    }
}
