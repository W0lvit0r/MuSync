package org.wolvitor.migrations;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.repos.CharacterRepository;
import org.wolvitor.Inventory.entities.InventoryItem;
import org.wolvitor.Inventory.repos.InventoryItemRepository;
import org.wolvitor.Inventory.services.CharacterInventoryService;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.common.entitites.SettingsEntity;
import org.wolvitor.common.entitites.User;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.repos.CatalogItemRepository;
import org.wolvitor.common.repos.UserRepository;
import org.wolvitor.dtos.Inventory.AddInventoryItemRequestDTO;
import org.wolvitor.enums.ItemType;
import org.wolvitor.enums.Rarity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

// Real PostgreSQL, real transactions: parallel adds of an item the character
// doesn't hold yet. Without the character row lock every request would see
// "no stack yet" and insert one, and all but one would hit the partial unique
// index (V11) with a 500.
@Import(CharacterInventoryService.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class InventoryAddConcurrencyTest extends PostgresMigrationTestBase {

    private static final int PARALLEL_REQUESTS = 4;

    @Autowired
    private CharacterInventoryService service;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private CampaignRepository campaignRepository;
    @Autowired
    private CharacterRepository characterRepository;
    @Autowired
    private CatalogItemRepository catalogItemRepository;
    @Autowired
    private InventoryItemRepository inventoryItemRepository;

    private final List<Runnable> cleanup = new ArrayList<>();

    @AfterEach
    void cleanUp() {
        Collections.reverse(cleanup);
        cleanup.forEach(Runnable::run);
    }

    @Test
    void parallelAddsOfANewStackableItemEndInOneStack() throws Exception {
        User owner = userRepository.save(new User(null, "Owner", "owner-add-race@example.invalid", null, null, true, null, null));
        cleanup.add(() -> userRepository.delete(owner));
        Campaign campaign = campaignRepository.save(new Campaign("Add Race", "code-add-race",
                List.of(owner), owner, Collections.emptyList(), new SettingsEntity(null, "Add Race", false)));
        cleanup.add(() -> campaignRepository.delete(campaign));
        Character character = new Character();
        character.setCampaignId(campaign.getId());
        character.setOwnerId(owner.getId());
        character.setName("Hoarder");
        Character savedCharacter = characterRepository.save(character);
        cleanup.add(() -> characterRepository.delete(savedCharacter));
        CatalogItem candle = new CatalogItem(null, "Racing Candle", null, ItemType.GEAR, Rarity.COMMON, 0.1);
        candle.setCampaignId(campaign.getId());
        CatalogItem savedCandle = catalogItemRepository.save(candle);
        cleanup.add(() -> catalogItemRepository.delete(savedCandle));
        cleanup.add(() -> inventoryItemRepository.deleteAll(
                inventoryItemRepository.findByCharacterIdOrderByIdAsc(savedCharacter.getId())));

        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(PARALLEL_REQUESTS);
        try {
            List<Future<Integer>> results = new ArrayList<>();
            for (int i = 0; i < PARALLEL_REQUESTS; i++) {
                results.add(pool.submit(() -> {
                    start.await();
                    return service.addItem(campaign.getId(), owner.getId(), savedCharacter.getId(),
                            new AddInventoryItemRequestDTO(savedCandle.getId(), 2)).getStatusCode().value();
                }));
            }
            start.countDown();
            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> result : results) {
                statuses.add(result.get(30, TimeUnit.SECONDS));
            }

            assertThat(statuses).containsOnly(200);
            List<InventoryItem> entries = inventoryItemRepository.findByCharacterIdOrderByIdAsc(savedCharacter.getId());
            assertThat(entries).singleElement().satisfies(stack -> {
                assertThat(stack.isStackable()).isTrue();
                assertThat(stack.getQuantity()).isEqualTo(2 * PARALLEL_REQUESTS);
            });
        } finally {
            pool.shutdownNow();
        }
    }
}
