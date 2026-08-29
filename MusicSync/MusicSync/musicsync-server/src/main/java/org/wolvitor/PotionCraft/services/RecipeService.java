package org.wolvitor.PotionCraft.services;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.wolvitor.PotionCraft.entities.PlayerRecipeProgress;
import org.wolvitor.PotionCraft.entities.Recipe;
import org.wolvitor.PotionCraft.entities.RecipeIngredient;
import org.wolvitor.PotionCraft.repos.PlayerRecipeProgressRepository;
import org.wolvitor.PotionCraft.repos.RecipeRepository;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.dtos.common.CatalogItemDTO;
import org.wolvitor.dtos.PotionCraft.RecipeDTO;
import org.wolvitor.dtos.PotionCraft.RecipeIngredientDTO;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RecipeService {

    @Autowired
    private final RecipeRepository recipeRepository;

    @Autowired
    private final PlayerRecipeProgressRepository playerRecipeProgressRepository;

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
        dto.setItemResult(toCatalogItemDto(entity.getItemResult()));
        dto.setHours(entity.getHours());
        dto.setDc(entity.getDc());
        dto.setLearned(progress != null ? progress.getLearned() : false);
        dto.setLearnedAmount(progress != null ? progress.getLearnedAmount() : 0);
        dto.setIngredients(entity.getIngredients().stream().map(this::toIngredientDto).toList());
        return dto;
    }

    private RecipeIngredientDTO toIngredientDto(RecipeIngredient entity) {
        RecipeIngredientDTO dto = new RecipeIngredientDTO();
        dto.setCatalogItem(toCatalogItemDto(entity.getCatalogItem()));
        dto.setQuantity(entity.getQuantity());
        return dto;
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
