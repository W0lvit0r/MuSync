package org.wolvitor.PotionCraft.services;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.wolvitor.PotionCraft.entities.PlayerRecipeProgress;
import org.wolvitor.PotionCraft.entities.Recipe;
import org.wolvitor.PotionCraft.entities.RecipeIngredient;
import org.wolvitor.PotionCraft.repos.PlayerRecipeProgressRepository;
import org.wolvitor.PotionCraft.repos.RecipeRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.repos.CatalogItemRepository;
import org.wolvitor.common.utils.CampaignAuthUtils;
import org.wolvitor.common.utils.CatalogItemMapper;
import org.wolvitor.dtos.PotionCraft.CreateRecipeIngredientRequestDTO;
import org.wolvitor.dtos.PotionCraft.CreateRecipeRequestDTO;
import org.wolvitor.dtos.PotionCraft.RecipeDTO;
import org.wolvitor.dtos.PotionCraft.RecipeIngredientDTO;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RecipeService {

    private static final int MAX_INGREDIENTS = 6;

    @Autowired
    private final RecipeRepository recipeRepository;

    @Autowired
    private final PlayerRecipeProgressRepository playerRecipeProgressRepository;

    private final CampaignRepository campaignRepository;

    private final CatalogItemRepository catalogItemRepository;

    public List<RecipeDTO> getAllRecipes(Long campaignId, Long userId) {
        Map<Long, PlayerRecipeProgress> progressByRecipeId = playerRecipeProgressRepository
                .findByCampaignIdAndUserId(campaignId, userId)
                .stream()
                .collect(Collectors.toMap(PlayerRecipeProgress::getRecipeId, Function.identity()));

        return recipeRepository.findByCampaignId(campaignId).stream()
                .map(recipe -> toDto(recipe, progressByRecipeId.get(recipe.getId())))
                .toList();
    }

    private RecipeDTO toDto(Recipe entity, PlayerRecipeProgress progress) {
        RecipeDTO dto = new RecipeDTO();
        dto.setId(entity.getId());
        dto.setName(entity.getName());
        dto.setItemResult(CatalogItemMapper.toDto(entity.getItemResult()));
        dto.setHours(entity.getHours());
        dto.setDc(entity.getDc());
        dto.setLearned(progress != null ? progress.getLearned() : false);
        dto.setLearnedAmount(progress != null ? progress.getLearnedAmount() : 0);
        dto.setIngredients(entity.getIngredients().stream().map(this::toIngredientDto).toList());
        return dto;
    }

    private RecipeIngredientDTO toIngredientDto(RecipeIngredient entity) {
        RecipeIngredientDTO dto = new RecipeIngredientDTO();
        dto.setCatalogItem(CatalogItemMapper.toDto(entity.getCatalogItem()));
        dto.setQuantity(entity.getQuantity());
        return dto;
    }

    public ResponseEntity<?> createRecipe(Long campaignId, Long userId, CreateRecipeRequestDTO request) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "only the campaign's DM can create recipes"));
        }

        if (request.getName() == null || request.getName().isBlank()) {
            return badRequest("name is required");
        }
        if (request.getHours() == null || request.getHours() < 1) {
            return badRequest("hours is required");
        }
        if (request.getDc() == null || request.getDc() < 1) {
            return badRequest("dc is required");
        }
        if (request.getItemResultCatalogItemId() == null) {
            return badRequest("itemResultCatalogItemId is required");
        }
        List<CreateRecipeIngredientRequestDTO> ingredientRequests = request.getIngredients();
        if (ingredientRequests == null || ingredientRequests.isEmpty()) {
            return badRequest("at least 1 ingredient is required");
        }
        if (ingredientRequests.size() > MAX_INGREDIENTS) {
            return badRequest("at most " + MAX_INGREDIENTS + " ingredients are allowed");
        }
        List<Long> ingredientItemIds = ingredientRequests.stream()
                .map(CreateRecipeIngredientRequestDTO::getCatalogItemId)
                .toList();
        if (new HashSet<>(ingredientItemIds).size() != ingredientItemIds.size()) {
            return badRequest("ingredients must all be different items");
        }
        for (CreateRecipeIngredientRequestDTO ingredientRequest : ingredientRequests) {
            if (ingredientRequest.getCatalogItemId() == null) {
                return badRequest("catalogItemId is required for every ingredient");
            }
            if (ingredientRequest.getQuantity() == null || ingredientRequest.getQuantity() < 1) {
                return badRequest("quantity must be at least 1 for every ingredient");
            }
        }

        Optional<CatalogItem> resultItemOptional = findVisibleCatalogItem(request.getItemResultCatalogItemId(), campaignId);
        if (resultItemOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        List<RecipeIngredient> ingredients = new ArrayList<>();
        for (CreateRecipeIngredientRequestDTO ingredientRequest : ingredientRequests) {
            Optional<CatalogItem> ingredientItemOptional = findVisibleCatalogItem(ingredientRequest.getCatalogItemId(), campaignId);
            if (ingredientItemOptional.isEmpty()) {
                return ResponseEntity.notFound().build();
            }
            ingredients.add(new RecipeIngredient(null, null, ingredientItemOptional.get(), ingredientRequest.getQuantity()));
        }

        Recipe recipe = new Recipe(null, request.getName(), campaignOptional.get(), resultItemOptional.get(),
                request.getHours(), request.getDc(), new ArrayList<>());
        for (RecipeIngredient ingredient : ingredients) {
            ingredient.setRecipe(recipe);
            recipe.getIngredients().add(ingredient);
        }

        Recipe saved = recipeRepository.save(recipe);
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(saved, null));
    }

    // Visible = global (campaignId null) or homebrew belonging to this campaign -
    // same rule CatalogItemRepository.findVisibleToCampaign already enforces for listing.
    private Optional<CatalogItem> findVisibleCatalogItem(Long catalogItemId, Long campaignId) {
        return catalogItemRepository.findById(catalogItemId)
                .filter(item -> item.getCampaignId() == null || item.getCampaignId().equals(campaignId));
    }

    private ResponseEntity<?> badRequest(String message) {
        return ResponseEntity.badRequest().body(Map.of("message", message));
    }
}
