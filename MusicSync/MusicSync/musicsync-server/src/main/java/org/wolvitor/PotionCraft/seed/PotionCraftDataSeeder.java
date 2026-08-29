package org.wolvitor.PotionCraft.seed;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.wolvitor.PotionCraft.entities.Recipe;
import org.wolvitor.PotionCraft.entities.RecipeIngredient;
import org.wolvitor.PotionCraft.repos.RecipeRepository;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.repos.CatalogItemRepository;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.enums.ItemCategory;

import java.util.ArrayList;
import java.util.List;

@Component
@Profile("seed")
@RequiredArgsConstructor
@Slf4j
public class PotionCraftDataSeeder implements CommandLineRunner {

    private final CatalogItemRepository catalogItemRepository;
    private final RecipeRepository recipeRepository;
    private final CampaignRepository campaignRepository;

    @Override
    @Transactional
    public void run(String... args) {
        if (recipeRepository.count() > 0) {
            return;
        }

        List<Campaign> campaigns = campaignRepository.findAll();
        if (campaigns.isEmpty()) {
            log.info("PotionCraft dev seed skipped: no campaign exists yet to attach recipes to.");
            return;
        }
        Campaign campaign = campaigns.get(0);

        CatalogItem healingPotion = catalogItemRepository.save(new CatalogItem(
                null, "Minor Healing Potion", "Restores a small amount of health.", ItemCategory.MAGIC_ITEMS, "Common", 0.5));
        CatalogItem herb = catalogItemRepository.save(new CatalogItem(
                null, "Sunpetal Herb", "A common healing herb.", ItemCategory.INGREDIENTS, "Common", 0.1));
        CatalogItem vial = catalogItemRepository.save(new CatalogItem(
                null, "Iron Vial", "A small glass vial.", ItemCategory.INGREDIENTS, "Common", 0.2));

        Recipe healingRecipe = new Recipe(null, "Minor Healing Potion", campaign, healingPotion, 2, 10, new ArrayList<>());
        healingRecipe.getIngredients().add(new RecipeIngredient(null, healingRecipe, herb, 2));
        healingRecipe.getIngredients().add(new RecipeIngredient(null, healingRecipe, vial, 1));
        recipeRepository.save(healingRecipe);

        CatalogItem fireBomb = catalogItemRepository.save(new CatalogItem(
                null, "Fire Bomb", "Explodes on impact, dealing fire damage.", ItemCategory.MAGIC_ITEMS, "Uncommon", 0.8));
        CatalogItem sulfur = catalogItemRepository.save(new CatalogItem(
                null, "Sulfur Dust", "Fine yellow powder with a sharp smell.", ItemCategory.INGREDIENTS, "Common", 0.1));

        Recipe fireBombRecipe = new Recipe(null, "Fire Bomb", campaign, fireBomb, 4, 14, new ArrayList<>());
        fireBombRecipe.getIngredients().add(new RecipeIngredient(null, fireBombRecipe, sulfur, 3));
        recipeRepository.save(fireBombRecipe);

        log.info("PotionCraft dev seed data inserted: {} catalog items, {} recipes, attached to campaign id={} name='{}'.",
                5, 2, campaign.getId(), campaign.getName());
    }
}
