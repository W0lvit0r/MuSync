package org.wolvitor.Inventory.seed;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.wolvitor.Inventory.entities.InventoryItem;
import org.wolvitor.Inventory.repos.InventoryItemRepository;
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
public class InventoryDataSeeder implements CommandLineRunner {

    private static final String TEST_USER_NAME = "inventory-tester";
    private static final String TEST_LOGIN_CODE = "letmein";

    private final CatalogItemRepository catalogItemRepository;
    private final InventoryItemRepository inventoryItemRepository;
    private final CampaignRepository campaignRepository;
    private final UserRepository userRepository;

    @Override
    @Transactional
    public void run(String... args) {
        // Guards on InventoryItem, not CatalogItem: PotionCraftDataSeeder
        // also inserts CatalogItems, and both seeders can run in the same
        // "seed" profile boot. Guarding on the table only this seeder
        // writes to avoids the two skipping each other.
        if (inventoryItemRepository.count() > 0) {
            log.info("Inventory dev seed skipped: inventory items already exist.");
            return;
        }

        // Self-contained: creates its own test user and campaign instead of
        // relying on data created earlier through the UI.
        User testUser = new User();
        testUser.setName(TEST_USER_NAME);
        testUser.setEmail("inventory-tester@example.invalid");
        testUser.setLoginCode(AuthUtils.encryptPassword(TEST_LOGIN_CODE));
        testUser.setAccepted(true);
        testUser = userRepository.save(testUser);

        SettingsEntity settings = new SettingsEntity(null, "Inventory Test Campaign", false);

        Campaign campaign = new Campaign(
                "Inventory Test Campaign",
                "inventory-test-passcode",
                List.of(testUser),
                testUser,
                new ArrayList<>(),
                settings);
        campaign = campaignRepository.save(campaign);

        // SRD items are seeded globally by Flyway (V8/V9) -- reuse them.
        CatalogItem longsword = globalItem("Longsword");
        globalItem("Leather");
        globalItem("Backpack");
        CatalogItem rations = globalItem("Rations (1 day)");
        globalItem("Torch");
        globalItem("Bedroll");

        // Demo items that aren't SRD gear. Find-or-create: PotionCraftDataSeeder
        // creates some of the same ingredients, and the two seeders run in
        // either order.
        CatalogItem ringOfProtection = findOrCreate("Ring of Protection", "Grants a small bonus to AC.", ItemType.MAGIC_ITEMS, Rarity.RARE, 0.1);
        if (!ringOfProtection.isAttunable()) {
            ringOfProtection.setAttunable(true);
            catalogItemRepository.save(ringOfProtection);
        }
        findOrCreate("Bag of Holding", "Holds far more than it should.", ItemType.MAGIC_ITEMS, Rarity.UNCOMMON, 15.0);
        findOrCreate("Wand of Magic Missile", "Fires a reliable bolt of force.", ItemType.MAGIC_ITEMS, Rarity.UNCOMMON, 1.0);
        findOrCreate("Scroll of Fireball", "A single-use fireball spell.", ItemType.SPELLSCROLLS, Rarity.RARE, 0.1);
        findOrCreate("Scroll of Identify", "A single-use identify spell.", ItemType.SPELLSCROLLS, Rarity.COMMON, 0.1);
        findOrCreate("Scroll of Mage Armor", "A single-use mage armor spell.", ItemType.SPELLSCROLLS, Rarity.COMMON, 0.1);
        CatalogItem herb = findOrCreate("Sunpetal Herb", "A common healing herb.", ItemType.INGREDIENTS, Rarity.COMMON, 0.1);
        findOrCreate("Iron Vial", "A small glass vial.", ItemType.INGREDIENTS, Rarity.COMMON, 0.2);
        findOrCreate("Sulfur Dust", "Fine yellow powder with a sharp smell.", ItemType.INGREDIENTS, Rarity.COMMON, 0.1);

        // Enough of a few items for the test player to immediately exercise
        // add/remove/move-to-party without going through the DM-creation
        // endpoint first.
        inventoryItemRepository.save(new InventoryItem(null, campaign.getId(), testUser.getId(), longsword, 1));
        inventoryItemRepository.save(new InventoryItem(null, campaign.getId(), testUser.getId(), herb, 5));
        inventoryItemRepository.save(new InventoryItem(null, campaign.getId(), testUser.getId(), rations, 3));

        log.info("Inventory dev seed inserted: campaign id={} '{}' | login username='{}' loginCode='{}' | " +
                        "demo magic items, scrolls and ingredients, 3 starter inventory holdings for the test player.",
                campaign.getId(), campaign.getName(), TEST_USER_NAME, TEST_LOGIN_CODE);
    }

    private CatalogItem globalItem(String name) {
        return catalogItemRepository.findFirstByNameAndCampaignIdIsNullOrderByIdAsc(name)
                .orElseThrow(() -> new IllegalStateException(
                        "global catalog item '" + name + "' is missing -- have the Flyway seed migrations run?"));
    }

    private CatalogItem findOrCreate(String name, String description, ItemType itemType, Rarity rarity, Double weight) {
        return catalogItemRepository.findFirstByNameAndCampaignIdIsNullOrderByIdAsc(name)
                .orElseGet(() -> catalogItemRepository.save(new CatalogItem(null, name, description, itemType, rarity, weight)));
    }
}
