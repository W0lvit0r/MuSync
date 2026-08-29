package org.wolvitor.PotionCraft.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.wolvitor.PotionCraft.entities.PlayerRecipeProgress;
import org.wolvitor.PotionCraft.entities.Recipe;
import org.wolvitor.PotionCraft.entities.RecipeIngredient;
import org.wolvitor.PotionCraft.repos.PlayerRecipeProgressRepository;
import org.wolvitor.PotionCraft.repos.RecipeRepository;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.dtos.PotionCraft.RecipeDTO;
import org.wolvitor.enums.ItemCategory;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RecipeServiceTest {

    @Mock
    private RecipeRepository recipeRepository;

    @Mock
    private PlayerRecipeProgressRepository playerRecipeProgressRepository;

    @InjectMocks
    private RecipeService recipeService;

    @Test
    void mapsRecipeEntityToDtoWithNestedIngredientsAndResultItem() {
        CatalogItem resultItem = new CatalogItem(1L, "Minor Healing Potion", "Restores health.", ItemCategory.MAGIC_ITEMS, "Common", 0.5);
        CatalogItem herb = new CatalogItem(2L, "Sunpetal Herb", "A herb.", ItemCategory.INGREDIENTS, "Common", 0.1);

        Recipe recipe = new Recipe(10L, "Minor Healing Potion", null, resultItem, 2, 10, new ArrayList<>());
        recipe.getIngredients().add(new RecipeIngredient(20L, recipe, herb, 2));

        when(recipeRepository.findByCampaignId(99L)).thenReturn(List.of(recipe));
        when(playerRecipeProgressRepository.findByCampaignIdAndUserId(99L, 1L)).thenReturn(List.of());

        List<RecipeDTO> result = recipeService.getAllRecipes(99L, 1L);

        assertThat(result).hasSize(1);
        RecipeDTO dto = result.get(0);
        assertThat(dto.getId()).isEqualTo(10L);
        assertThat(dto.getName()).isEqualTo("Minor Healing Potion");
        assertThat(dto.getHours()).isEqualTo(2);
        assertThat(dto.getDc()).isEqualTo(10);
        assertThat(dto.getLearned()).isFalse();
        assertThat(dto.getLearnedAmount()).isEqualTo(0);

        assertThat(dto.getItemResult().getId()).isEqualTo(1L);
        assertThat(dto.getItemResult().getName()).isEqualTo("Minor Healing Potion");
        assertThat(dto.getItemResult().getDescription()).isEqualTo("Restores health.");
        assertThat(dto.getItemResult().getCategory()).isEqualTo(ItemCategory.MAGIC_ITEMS);
        assertThat(dto.getItemResult().getRarity()).isEqualTo("Common");
        assertThat(dto.getItemResult().getWeight()).isEqualTo(0.5);

        assertThat(dto.getIngredients()).hasSize(1);
        assertThat(dto.getIngredients().get(0).getQuantity()).isEqualTo(2);
        assertThat(dto.getIngredients().get(0).getCatalogItem().getId()).isEqualTo(2L);
        assertThat(dto.getIngredients().get(0).getCatalogItem().getName()).isEqualTo("Sunpetal Herb");
        assertThat(dto.getIngredients().get(0).getCatalogItem().getDescription()).isEqualTo("A herb.");
        assertThat(dto.getIngredients().get(0).getCatalogItem().getCategory()).isEqualTo(ItemCategory.INGREDIENTS);
        assertThat(dto.getIngredients().get(0).getCatalogItem().getRarity()).isEqualTo("Common");
        assertThat(dto.getIngredients().get(0).getCatalogItem().getWeight()).isEqualTo(0.1);
    }

    @Test
    void returnsEmptyListWhenNoRecipesExist() {
        when(recipeRepository.findByCampaignId(99L)).thenReturn(List.of());
        when(playerRecipeProgressRepository.findByCampaignIdAndUserId(99L, 1L)).thenReturn(List.of());

        List<RecipeDTO> result = recipeService.getAllRecipes(99L, 1L);

        assertThat(result).isEmpty();
    }

    @Test
    void mergesCallingUsersProgressIntoLearnedFields() {
        CatalogItem item = new CatalogItem(1L, "Test Item", null, ItemCategory.MISC, null, null);
        Recipe recipe = new Recipe(10L, "Test Recipe", null, item, 2, 10, new ArrayList<>());

        when(recipeRepository.findByCampaignId(99L)).thenReturn(List.of(recipe));
        when(playerRecipeProgressRepository.findByCampaignIdAndUserId(99L, 1L))
                .thenReturn(List.of(new PlayerRecipeProgress(500L, 99L, 1L, 10L, 7, false)));

        List<RecipeDTO> result = recipeService.getAllRecipes(99L, 1L);

        assertThat(result.get(0).getLearned()).isFalse();
        assertThat(result.get(0).getLearnedAmount()).isEqualTo(7);
    }

    @Test
    void twoDifferentUsersSeeIndependentProgressForSameRecipe() {
        CatalogItem item = new CatalogItem(1L, "Test Item", null, ItemCategory.MISC, null, null);
        Recipe recipe = new Recipe(10L, "Test Recipe", null, item, 2, 10, new ArrayList<>());

        when(recipeRepository.findByCampaignId(99L)).thenReturn(List.of(recipe));
        when(playerRecipeProgressRepository.findByCampaignIdAndUserId(99L, 1L))
                .thenReturn(List.of(new PlayerRecipeProgress(500L, 99L, 1L, 10L, 7, false)));
        when(playerRecipeProgressRepository.findByCampaignIdAndUserId(99L, 2L))
                .thenReturn(List.of(new PlayerRecipeProgress(501L, 99L, 2L, 10L, 15, true)));

        RecipeDTO forUser1 = recipeService.getAllRecipes(99L, 1L).get(0);
        RecipeDTO forUser2 = recipeService.getAllRecipes(99L, 2L).get(0);

        assertThat(forUser1.getLearnedAmount()).isEqualTo(7);
        assertThat(forUser1.getLearned()).isFalse();
        assertThat(forUser2.getLearnedAmount()).isEqualTo(15);
        assertThat(forUser2.getLearned()).isTrue();
    }

    @Test
    void mergesProgressIndependentlyAcrossMultipleRecipesInOneCall() {
        CatalogItem item = new CatalogItem(1L, "Test Item", null, ItemCategory.MISC, null, null);
        Recipe recipeWithProgress = new Recipe(10L, "Recipe With Progress", null, item, 2, 10, new ArrayList<>());
        Recipe recipeWithoutProgress = new Recipe(11L, "Recipe Without Progress", null, item, 3, 15, new ArrayList<>());

        when(recipeRepository.findByCampaignId(99L)).thenReturn(List.of(recipeWithProgress, recipeWithoutProgress));
        when(playerRecipeProgressRepository.findByCampaignIdAndUserId(99L, 1L))
                .thenReturn(List.of(new PlayerRecipeProgress(500L, 99L, 1L, 10L, 7, false)));

        List<RecipeDTO> result = recipeService.getAllRecipes(99L, 1L);

        assertThat(result).hasSize(2);
        RecipeDTO withProgress = result.stream().filter(r -> r.getId().equals(10L)).findFirst().orElseThrow();
        RecipeDTO withoutProgress = result.stream().filter(r -> r.getId().equals(11L)).findFirst().orElseThrow();

        assertThat(withProgress.getLearnedAmount()).isEqualTo(7);
        assertThat(withProgress.getLearned()).isFalse();
        assertThat(withoutProgress.getLearnedAmount()).isEqualTo(0);
        assertThat(withoutProgress.getLearned()).isFalse();
    }
}
