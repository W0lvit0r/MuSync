package org.wolvitor.PotionCraft.services;

import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.wolvitor.PotionCraft.entities.BrewSession;
import org.wolvitor.PotionCraft.entities.PlayerIngredientHolding;
import org.wolvitor.PotionCraft.entities.PlayerRecipeProgress;
import org.wolvitor.PotionCraft.entities.Recipe;
import org.wolvitor.PotionCraft.entities.RecipeIngredient;
import org.wolvitor.PotionCraft.repos.BrewSessionRepository;
import org.wolvitor.PotionCraft.repos.PlayerIngredientHoldingRepository;
import org.wolvitor.PotionCraft.repos.PlayerRecipeProgressRepository;
import org.wolvitor.PotionCraft.repos.RecipeRepository;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.dtos.common.CatalogItemDTO;
import org.wolvitor.dtos.PotionCraft.BrewRollRequestDTO;
import org.wolvitor.dtos.PotionCraft.BrewRollResponseDTO;
import org.wolvitor.dtos.PotionCraft.BrewStartResponseDTO;
import org.wolvitor.enums.BrewOutcome;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class BrewService {

    private final RecipeRepository recipeRepository;
    private final PlayerRecipeProgressRepository playerRecipeProgressRepository;
    private final PlayerIngredientHoldingRepository playerIngredientHoldingRepository;
    private final BrewSessionRepository brewSessionRepository;
    private final DiceRoller diceRoller;

    @Transactional
    public ResponseEntity<?> start(Long campaignId, Long recipeId, Long userId) {
        Optional<Recipe> recipeOptional = recipeRepository.findById(recipeId);
        if (recipeOptional.isEmpty()
                || recipeOptional.get().getCampaign() == null
                || !recipeOptional.get().getCampaign().getId().equals(campaignId)) {
            return ResponseEntity.notFound().build();
        }
        Recipe recipe = recipeOptional.get();

        Optional<PlayerRecipeProgress> progress = playerRecipeProgressRepository
                .findByCampaignIdAndUserIdAndRecipeId(campaignId, userId, recipeId);
        if (progress.isEmpty() || !Boolean.TRUE.equals(progress.get().getLearned())) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "recipe not yet learned"));
        }

        if (brewSessionRepository.findByCampaignIdAndUserIdAndRecipeId(campaignId, userId, recipeId).isPresent()) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "a brew session for this recipe is already in progress"));
        }

        Map<Long, PlayerIngredientHolding> holdingsByCatalogItemId = new HashMap<>();
        for (RecipeIngredient ingredient : recipe.getIngredients()) {
            Long catalogItemId = ingredient.getCatalogItem().getId();
            Optional<PlayerIngredientHolding> holding = playerIngredientHoldingRepository
                    .findByCampaignIdAndUserIdAndCatalogItem_Id(campaignId, userId, catalogItemId);
            if (holding.isEmpty() || holding.get().getQuantity() < ingredient.getQuantity()) {
                return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "insufficient ingredients"));
            }
            holdingsByCatalogItemId.put(catalogItemId, holding.get());
        }

        for (RecipeIngredient ingredient : recipe.getIngredients()) {
            PlayerIngredientHolding holding = holdingsByCatalogItemId.get(ingredient.getCatalogItem().getId());
            holding.setQuantity(holding.getQuantity() - ingredient.getQuantity());
            playerIngredientHoldingRepository.save(holding);
        }

        BrewSession session = new BrewSession(null, campaignId, userId, recipeId, 0, 0);
        try {
            session = brewSessionRepository.save(session);
        } catch (DataIntegrityViolationException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "concurrent brew start attempt, please retry"));
        }

        BrewStartResponseDTO response = new BrewStartResponseDTO(
                session.getId(), session.getInvestedHours(), session.getBrewingProgress(), recipe.getHours(), recipe.getDc());
        return ResponseEntity.ok(response);
    }

    @Transactional
    public ResponseEntity<?> roll(Long campaignId, Long sessionId, Long userId, BrewRollRequestDTO request) {
        if (request.getDie() == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "die is required"));
        }
        if (request.getBonus() == null || request.getBonus() < 0 || request.getBonus() > 5) {
            return ResponseEntity.badRequest().body(Map.of("message", "bonus must be between 0 and 5"));
        }

        Optional<BrewSession> sessionOptional = brewSessionRepository.findByIdAndCampaignIdAndUserId(sessionId, campaignId, userId);
        if (sessionOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        BrewSession session = sessionOptional.get();

        Optional<Recipe> recipeOptional = recipeRepository.findById(session.getRecipeId());
        if (recipeOptional.isEmpty()) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "recipe no longer exists"));
        }
        Recipe recipe = recipeOptional.get();

        int roll = diceRoller.roll(request.getDie());
        int total = roll + request.getBonus();
        int newBrewingProgress = session.getBrewingProgress() + total;
        int newInvestedHours = session.getInvestedHours() + 1;

        if (newBrewingProgress > recipe.getDc()) {
            addResultItemToHoldings(campaignId, userId, recipe);
            brewSessionRepository.delete(session);
            CatalogItemDTO resultItemDto = toCatalogItemDto(recipe.getItemResult());
            BrewRollResponseDTO response = new BrewRollResponseDTO(roll, total, newBrewingProgress, newInvestedHours, BrewOutcome.SUCCESS, resultItemDto);
            return ResponseEntity.ok(response);
        }

        if (newInvestedHours >= recipe.getHours()) {
            brewSessionRepository.delete(session);
            BrewRollResponseDTO response = new BrewRollResponseDTO(roll, total, newBrewingProgress, newInvestedHours, BrewOutcome.FAILED, null);
            return ResponseEntity.ok(response);
        }

        session.setBrewingProgress(newBrewingProgress);
        session.setInvestedHours(newInvestedHours);
        brewSessionRepository.save(session);
        BrewRollResponseDTO response = new BrewRollResponseDTO(roll, total, newBrewingProgress, newInvestedHours, BrewOutcome.IN_PROGRESS, null);
        return ResponseEntity.ok(response);
    }

    @Transactional
    public ResponseEntity<?> abort(Long campaignId, Long sessionId, Long userId) {
        Optional<BrewSession> sessionOptional = brewSessionRepository.findByIdAndCampaignIdAndUserId(sessionId, campaignId, userId);
        if (sessionOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        BrewSession session = sessionOptional.get();

        Optional<Recipe> recipeOptional = recipeRepository.findById(session.getRecipeId());
        if (recipeOptional.isPresent()) {
            refundIngredients(campaignId, userId, recipeOptional.get());
        }

        brewSessionRepository.delete(session);
        return ResponseEntity.ok().build();
    }

    private void addResultItemToHoldings(Long campaignId, Long userId, Recipe recipe) {
        CatalogItem resultItem = recipe.getItemResult();
        PlayerIngredientHolding holding = playerIngredientHoldingRepository
                .findByCampaignIdAndUserIdAndCatalogItem_Id(campaignId, userId, resultItem.getId())
                .orElseGet(() -> new PlayerIngredientHolding(null, campaignId, userId, resultItem, 0));
        holding.setQuantity(holding.getQuantity() + 1);
        playerIngredientHoldingRepository.save(holding);
    }

    private void refundIngredients(Long campaignId, Long userId, Recipe recipe) {
        for (RecipeIngredient ingredient : recipe.getIngredients()) {
            CatalogItem catalogItem = ingredient.getCatalogItem();
            PlayerIngredientHolding holding = playerIngredientHoldingRepository
                    .findByCampaignIdAndUserIdAndCatalogItem_Id(campaignId, userId, catalogItem.getId())
                    .orElseGet(() -> new PlayerIngredientHolding(null, campaignId, userId, catalogItem, 0));
            holding.setQuantity(holding.getQuantity() + ingredient.getQuantity());
            playerIngredientHoldingRepository.save(holding);
        }
    }

    private CatalogItemDTO toCatalogItemDto(CatalogItem entity) {
        if (entity == null) {
            return null;
        }
        CatalogItemDTO dto = new CatalogItemDTO();
        dto.setId(entity.getId());
        dto.setName(entity.getName());
        dto.setDescription(entity.getDescription());
        dto.setCategory(entity.getCategory());
        dto.setRarity(entity.getRarity());
        dto.setWeight(entity.getWeight());
        return dto;
    }
}
