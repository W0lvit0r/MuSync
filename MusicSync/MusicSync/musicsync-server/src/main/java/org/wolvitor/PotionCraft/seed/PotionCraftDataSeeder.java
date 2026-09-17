package org.wolvitor.PotionCraft.seed;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.wolvitor.PotionCraft.entities.PlayerIngredientHolding;
import org.wolvitor.PotionCraft.entities.Recipe;
import org.wolvitor.PotionCraft.entities.RecipeIngredient;
import org.wolvitor.PotionCraft.repos.PlayerIngredientHoldingRepository;
import org.wolvitor.PotionCraft.repos.RecipeRepository;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.SettingsEntity;
import org.wolvitor.common.entitites.User;
import org.wolvitor.common.repos.CatalogItemRepository;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.repos.UserRepository;
import org.wolvitor.common.utils.AuthUtils;
import org.wolvitor.enums.ItemType;
import org.wolvitor.enums.Rarity;

import java.util.ArrayList;
import java.util.List;

@Component
@Profile("seed")
@RequiredArgsConstructor
@Slf4j
public class PotionCraftDataSeeder implements CommandLineRunner {

    private static final String TEST_USER_NAME = "potioncraft-tester";
    private static final String TEST_LOGIN_CODE = "letmein";

    private final CatalogItemRepository catalogItemRepository;
    private final RecipeRepository recipeRepository;
    private final CampaignRepository campaignRepository;
    private final UserRepository userRepository;
    private final PlayerIngredientHoldingRepository playerIngredientHoldingRepository;

    @Override
    @Transactional
    public void run(String... args) {
        if (recipeRepository.count() > 0) {
            log.info("PotionCraft dev seed skipped: recipes already exist.");
            return;
        }

        // Self-contained: creates its own test user + campaign rather than
        // attaching to whatever campaign happens to exist at boot time. This
        // profile is meant to run alongside `local`, whose
        // ddl-auto=create-drop wipes the schema on every shutdown — relying
        // on a campaign created earlier through the UI would mean the "seed
        // runs at boot" window and the "account exists" window could never
        // overlap across a restart. Creating everything here means a single
        // `--spring.profiles.active=local,seed` startup is enough on its own.
        User testUser = new User();
        testUser.setName(TEST_USER_NAME);
        testUser.setEmail("potioncraft-tester@example.invalid");
        testUser.setLoginCode(AuthUtils.encryptPassword(TEST_LOGIN_CODE));
        testUser.setAccepted(true);
        testUser = userRepository.save(testUser);

        SettingsEntity settings = new SettingsEntity(null, "PotionCraft Test Campaign", false);

        Campaign campaign = new Campaign(
                "PotionCraft Test Campaign",
                "test-passcode",
                List.of(testUser),
                testUser,
                new ArrayList<>(),
                settings);
        campaign = campaignRepository.save(campaign);

        CatalogItem healingPotion = catalogItemRepository.save(new CatalogItem(
                null, "Minor Healing Potion", "Restores a small amount of health.", ItemType.MAGIC_ITEMS, Rarity.COMMON, 0.5));
        CatalogItem herb = catalogItemRepository.save(new CatalogItem(
                null, "Sunpetal Herb", "A common healing herb.", ItemType.INGREDIENTS, Rarity.COMMON, 0.1));
        CatalogItem vial = catalogItemRepository.save(new CatalogItem(
                null, "Iron Vial", "A small glass vial.", ItemType.INGREDIENTS, Rarity.COMMON, 0.2));

        Recipe healingRecipe = new Recipe(null, "Minor Healing Potion", campaign, healingPotion, 2, 10, new ArrayList<>());
        healingRecipe.getIngredients().add(new RecipeIngredient(null, healingRecipe, herb, 2));
        healingRecipe.getIngredients().add(new RecipeIngredient(null, healingRecipe, vial, 1));
        recipeRepository.save(healingRecipe);

        CatalogItem fireBomb = catalogItemRepository.save(new CatalogItem(
                null, "Fire Bomb", "Explodes on impact, dealing fire damage.", ItemType.MAGIC_ITEMS, Rarity.UNCOMMON, 0.8));
        CatalogItem sulfur = catalogItemRepository.save(new CatalogItem(
                null, "Sulfur Dust", "Fine yellow powder with a sharp smell.", ItemType.INGREDIENTS, Rarity.COMMON, 0.1));

        Recipe fireBombRecipe = new Recipe(null, "Fire Bomb", campaign, fireBomb, 4, 14, new ArrayList<>());
        fireBombRecipe.getIngredients().add(new RecipeIngredient(null, fireBombRecipe, sulfur, 3));
        recipeRepository.save(fireBombRecipe);

        // Enough of each ingredient for several learn/brew cycles of both
        // recipes without running out mid-test.
        playerIngredientHoldingRepository.save(new PlayerIngredientHolding(null, campaign.getId(), testUser.getId(), herb, 10));
        playerIngredientHoldingRepository.save(new PlayerIngredientHolding(null, campaign.getId(), testUser.getId(), vial, 10));
        playerIngredientHoldingRepository.save(new PlayerIngredientHolding(null, campaign.getId(), testUser.getId(), sulfur, 10));

        log.info("PotionCraft dev seed inserted: campaign id={} '{}' | login username='{}' loginCode='{}' | " +
                        "5 catalog items, 2 recipes, ingredient holdings ({}x{}, {}x{}, {}x{}).",
                campaign.getId(), campaign.getName(), TEST_USER_NAME, TEST_LOGIN_CODE,
                10, herb.getName(), 10, vial.getName(), 10, sulfur.getName());
    }
}
