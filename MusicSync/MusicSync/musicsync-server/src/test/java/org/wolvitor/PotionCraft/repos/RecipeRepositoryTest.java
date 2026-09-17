package org.wolvitor.PotionCraft.repos;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.wolvitor.PotionCraft.entities.Recipe;
import org.wolvitor.PotionCraft.entities.RecipeIngredient;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.repos.CatalogItemRepository;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.enums.ItemType;
import org.wolvitor.enums.Rarity;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class RecipeRepositoryTest {

    @Autowired
    private RecipeRepository recipeRepository;

    @Autowired
    private RecipeIngredientRepository recipeIngredientRepository;

    @Autowired
    private CatalogItemRepository catalogItemRepository;

    @Autowired
    private CampaignRepository campaignRepository;

    @Test
    void savesAndFindsRecipeWithIngredientsAndResultItem() {
        Campaign campaign = campaignRepository.save(
                new Campaign("Healing Campaign", "HEALCODE", new ArrayList<>(), null, new ArrayList<>(), null));

        CatalogItem resultItem = catalogItemRepository.save(
                new CatalogItem(null, "Minor Healing Potion", "Restores a small amount of health.", ItemType.MAGIC_ITEMS, Rarity.COMMON, 0.5));
        CatalogItem herb = catalogItemRepository.save(
                new CatalogItem(null, "Sunpetal Herb", "A common healing herb.", ItemType.INGREDIENTS, Rarity.COMMON, 0.1));
        CatalogItem vial = catalogItemRepository.save(
                new CatalogItem(null, "Iron Vial", "A small glass vial.", ItemType.INGREDIENTS, Rarity.COMMON, 0.2));

        Recipe recipe = new Recipe(null, "Minor Healing Potion", campaign, resultItem, 2, 10, new ArrayList<>());
        recipe.getIngredients().add(new RecipeIngredient(null, recipe, herb, 2));
        recipe.getIngredients().add(new RecipeIngredient(null, recipe, vial, 1));

        Recipe saved = recipeRepository.save(recipe);
        Optional<Recipe> found = recipeRepository.findById(saved.getId());

        assertThat(found).isPresent();
        assertThat(found.get().getName()).isEqualTo("Minor Healing Potion");
        assertThat(found.get().getHours()).isEqualTo(2);
        assertThat(found.get().getDc()).isEqualTo(10);
        assertThat(found.get().getCampaign().getId()).isEqualTo(campaign.getId());
        assertThat(found.get().getItemResult().getId()).isEqualTo(resultItem.getId());
        assertThat(found.get().getItemResult().getName()).isEqualTo("Minor Healing Potion");

        List<RecipeIngredient> ingredients = found.get().getIngredients();
        assertThat(ingredients).hasSize(2);
        assertThat(ingredients).extracting(RecipeIngredient::getQuantity).containsExactlyInAnyOrder(2, 1);
        assertThat(ingredients).extracting(ri -> ri.getCatalogItem().getName())
                .containsExactlyInAnyOrder("Sunpetal Herb", "Iron Vial");
    }

    @Test
    void deletingRecipeCascadesToItsIngredients() {
        Campaign campaign = campaignRepository.save(
                new Campaign("Fire Campaign", "FIRECODE", new ArrayList<>(), null, new ArrayList<>(), null));

        CatalogItem resultItem = catalogItemRepository.save(
                new CatalogItem(null, "Fire Bomb", "Explodes on impact.", ItemType.MAGIC_ITEMS, Rarity.UNCOMMON, 0.8));
        CatalogItem sulfur = catalogItemRepository.save(
                new CatalogItem(null, "Sulfur Dust", "Fine yellow powder.", ItemType.INGREDIENTS, Rarity.COMMON, 0.1));

        Recipe recipe = new Recipe(null, "Fire Bomb", campaign, resultItem, 4, 14, new ArrayList<>());
        recipe.getIngredients().add(new RecipeIngredient(null, recipe, sulfur, 3));
        Recipe saved = recipeRepository.save(recipe);
        Long recipeId = saved.getId();

        recipeRepository.deleteById(recipeId);

        assertThat(recipeRepository.findById(recipeId)).isEmpty();
        assertThat(recipeIngredientRepository.findAll()).isEmpty();
    }

    @Test
    void findByCampaignIdReturnsOnlyRecipesForThatCampaign() {
        Campaign campaignA = campaignRepository.save(new Campaign("Campaign A", "CODEA", new ArrayList<>(), null, new ArrayList<>(), null));
        Campaign campaignB = campaignRepository.save(new Campaign("Campaign B", "CODEB", new ArrayList<>(), null, new ArrayList<>(), null));
        CatalogItem item = catalogItemRepository.save(new CatalogItem(null, "Test Item", null, ItemType.MISC, null, null));

        Recipe recipeA = recipeRepository.save(new Recipe(null, "Recipe A", campaignA, item, 1, 5, new ArrayList<>()));
        recipeRepository.save(new Recipe(null, "Recipe B", campaignB, item, 1, 5, new ArrayList<>()));

        List<Recipe> forA = recipeRepository.findByCampaignId(campaignA.getId());

        assertThat(forA).hasSize(1);
        assertThat(forA.get(0).getId()).isEqualTo(recipeA.getId());
    }
}
