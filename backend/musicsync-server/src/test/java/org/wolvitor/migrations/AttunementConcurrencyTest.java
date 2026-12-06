package org.wolvitor.migrations;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatusCode;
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
import org.wolvitor.dtos.Inventory.AttunementRequestDTO;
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

// MUSYNC-227 on real PostgreSQL with real transactions: two requests racing
// for the last attunement slot of one character -- exactly one may win.
@Import(CharacterInventoryService.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class AttunementConcurrencyTest extends PostgresMigrationTestBase {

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
    void onlyOneOfTwoParallelRequestsGetsTheLastSlot() throws Exception {
        User owner = userRepository.save(new User(null, "Owner", "owner-attune@example.invalid", null, null, true, null, null));
        cleanup.add(() -> userRepository.delete(owner));
        Campaign campaign = campaignRepository.save(new Campaign("Attunement Race", "code-attune",
                List.of(owner), owner, Collections.emptyList(), new SettingsEntity(null, "Attunement Race", false)));
        cleanup.add(() -> campaignRepository.delete(campaign));
        Character character = new Character();
        character.setCampaignId(campaign.getId());
        character.setOwnerId(owner.getId());
        character.setName("Racer");
        Character savedCharacter = characterRepository.save(character);
        cleanup.add(() -> characterRepository.delete(savedCharacter));
        CatalogItem ring = new CatalogItem(null, "Racing Ring", null, ItemType.MAGIC_ITEMS, Rarity.RARE, 0.1);
        ring.setAttunable(true);
        ring.setCampaignId(campaign.getId());
        CatalogItem savedRing = catalogItemRepository.save(ring);
        cleanup.add(() -> catalogItemRepository.delete(savedRing));

        List<InventoryItem> copies = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            InventoryItem copy = new InventoryItem(null, campaign.getId(), owner.getId(), savedRing, 1);
            copy.setCharacterId(savedCharacter.getId());
            copy.setStackable(false);
            copy.setAttuned(i < 2);
            copies.add(inventoryItemRepository.save(copy));
        }
        cleanup.add(() -> inventoryItemRepository.deleteAll(inventoryItemRepository.findByCharacterIdOrderByIdAsc(savedCharacter.getId())));

        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            List<Future<HttpStatusCode>> results = new ArrayList<>();
            for (InventoryItem copy : copies.subList(2, 4)) {
                results.add(pool.submit(() -> {
                    start.await();
                    return service.setAttunement(campaign.getId(), owner.getId(), savedCharacter.getId(), copy.getId(),
                            new AttunementRequestDTO(true)).getStatusCode();
                }));
            }
            start.countDown();
            List<Integer> statuses = new ArrayList<>();
            for (Future<HttpStatusCode> result : results) {
                statuses.add(result.get(30, TimeUnit.SECONDS).value());
            }

            assertThat(statuses).containsExactlyInAnyOrder(200, 409);
            assertThat(inventoryItemRepository.countByCharacterIdAndAttunedTrue(savedCharacter.getId())).isEqualTo(3);
        } finally {
            pool.shutdownNow();
        }
    }
}
