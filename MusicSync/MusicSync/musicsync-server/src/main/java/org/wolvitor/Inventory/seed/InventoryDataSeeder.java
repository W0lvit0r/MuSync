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

        // Self-contained for the same reason as PotionCraftDataSeeder: the
        // `local` profile's ddl-auto=create-drop wipes the schema on every
        // shutdown, so this can't depend on a campaign created earlier
        // through the UI.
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

        List<CatalogItem> seeded = new ArrayList<>();
        seeded.add(save(new CatalogItem(null, "Longsword", "A basic steel longsword.", ItemType.GEAR, Rarity.COMMON, 3.0)));
        seeded.add(save(new CatalogItem(null, "Leather Armor", "Simple protective leather.", ItemType.GEAR, Rarity.COMMON, 10.0)));
        seeded.add(save(new CatalogItem(null, "Traveler's Pack", "A sturdy backpack.", ItemType.GEAR, Rarity.COMMON, 5.0)));

        seeded.add(save(new CatalogItem(null, "Ring of Protection", "Grants a small bonus to AC.", ItemType.MAGIC_ITEMS, Rarity.RARE, 0.1)));
        seeded.add(save(new CatalogItem(null, "Bag of Holding", "Holds far more than it should.", ItemType.MAGIC_ITEMS, Rarity.UNCOMMON, 15.0)));
        seeded.add(save(new CatalogItem(null, "Wand of Magic Missile", "Fires a reliable bolt of force.", ItemType.MAGIC_ITEMS, Rarity.UNCOMMON, 1.0)));

        seeded.add(save(new CatalogItem(null, "Scroll of Fireball", "A single-use fireball spell.", ItemType.SPELLSCROLLS, Rarity.RARE, 0.1)));
        seeded.add(save(new CatalogItem(null, "Scroll of Identify", "A single-use identify spell.", ItemType.SPELLSCROLLS, Rarity.COMMON, 0.1)));
        seeded.add(save(new CatalogItem(null, "Scroll of Mage Armor", "A single-use mage armor spell.", ItemType.SPELLSCROLLS, Rarity.COMMON, 0.1)));

        seeded.add(save(new CatalogItem(null, "Sunpetal Herb", "A common healing herb.", ItemType.INGREDIENTS, Rarity.COMMON, 0.1)));
        seeded.add(save(new CatalogItem(null, "Iron Vial", "A small glass vial.", ItemType.INGREDIENTS, Rarity.COMMON, 0.2)));
        seeded.add(save(new CatalogItem(null, "Sulfur Dust", "Fine yellow powder with a sharp smell.", ItemType.INGREDIENTS, Rarity.COMMON, 0.1)));

        seeded.add(save(new CatalogItem(null, "Trail Rations", "A day's worth of food.", ItemType.MISC, Rarity.COMMON, 2.0)));
        seeded.add(save(new CatalogItem(null, "Torch", "Burns for about an hour.", ItemType.MISC, Rarity.COMMON, 1.0)));
        seeded.add(save(new CatalogItem(null, "Bedroll", "For a decent night's sleep.", ItemType.MISC, Rarity.COMMON, 7.0)));

        // Enough of a few items for the test player to immediately exercise
        // add/remove/move-to-party without going through the DM-creation
        // endpoint first.
        CatalogItem longsword = seeded.get(0);
        CatalogItem herb = seeded.get(9);
        CatalogItem rations = seeded.get(12);
        inventoryItemRepository.save(new InventoryItem(null, campaign.getId(), testUser.getId(), longsword, 1));
        inventoryItemRepository.save(new InventoryItem(null, campaign.getId(), testUser.getId(), herb, 5));
        inventoryItemRepository.save(new InventoryItem(null, campaign.getId(), testUser.getId(), rations, 3));

        log.info("Inventory dev seed inserted: campaign id={} '{}' | login username='{}' loginCode='{}' | " +
                        "15 catalog items (3 per item type), 3 starter inventory holdings for the test player.",
                campaign.getId(), campaign.getName(), TEST_USER_NAME, TEST_LOGIN_CODE);
    }

    private CatalogItem save(CatalogItem item) {
        return catalogItemRepository.save(item);
    }
}
