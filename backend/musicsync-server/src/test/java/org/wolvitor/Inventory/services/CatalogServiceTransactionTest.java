package org.wolvitor.Inventory.services;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.common.entitites.SettingsEntity;
import org.wolvitor.common.entitites.User;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.repos.CatalogItemRepository;
import org.wolvitor.common.repos.SettingsRepository;
import org.wolvitor.common.repos.UserRepository;
import org.wolvitor.dtos.Inventory.CatalogItemRequestDTO;
import org.wolvitor.enums.ItemType;
import org.wolvitor.enums.Rarity;

import java.util.Collections;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

// Real transaction boundaries (the test itself runs without a transaction):
// updateCatalogItem mutates a managed entity before it validates, so a
// rejected update must be rolled back instead of being flushed on commit.
@DataJpaTest
@Import({CatalogService.class, WeaponAttackActionSync.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class CatalogServiceTransactionTest {

    @Autowired
    private CatalogService catalogService;
    @Autowired
    private CatalogItemRepository catalogItemRepository;
    @Autowired
    private CampaignRepository campaignRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private SettingsRepository settingsRepository;

    @AfterEach
    void cleanUp() {
        catalogItemRepository.deleteAll();
        campaignRepository.deleteAll();
        settingsRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void aRejectedUpdateLeavesTheItemUnchanged() {
        User dm = userRepository.save(new User(null, "DM", "dm@example.invalid", null, null, true, null, null));
        // Built inline rather than pre-saved: with the test's own transaction
        // suppressed (NOT_SUPPORTED, below), a prior settingsRepository.save
        // would commit and detach before this save runs, and Campaign's
        // cascade = ALL would then try to persist() that detached entity.
        // A transient SettingsEntity is cascade-persisted within this one save.
        Campaign campaign = campaignRepository.save(new Campaign(
                "Test Campaign", "code-tx", Collections.singletonList(dm), dm, Collections.emptyList(),
                new SettingsEntity(null, "Test Campaign", false)));
        CatalogItem potion = new CatalogItem(null, "Potion", "Heals.", ItemType.MAGIC_ITEMS, Rarity.COMMON, 0.5);
        potion.setCampaignId(campaign.getId());
        Long itemId = catalogItemRepository.save(potion).getId();

        CatalogItemRequestDTO request = new CatalogItemRequestDTO();
        request.setDescription(Optional.of("Changed."));
        request.setName("   ");

        assertThat(catalogService.updateCatalogItem(campaign.getId(), dm.getId(), itemId, request).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);

        CatalogItem reloaded = catalogItemRepository.findById(itemId).orElseThrow();
        assertThat(reloaded.getName()).isEqualTo("Potion");
        assertThat(reloaded.getDescription()).isEqualTo("Heals.");
    }

    @Test
    void aValidUpdateIsStored() {
        User dm = userRepository.save(new User(null, "DM", "dm2@example.invalid", null, null, true, null, null));
        Campaign campaign = campaignRepository.save(new Campaign(
                "Test Campaign 2", "code-tx-2", Collections.singletonList(dm), dm, Collections.emptyList(),
                new SettingsEntity(null, "Test Campaign 2", false)));
        CatalogItem potion = new CatalogItem(null, "Potion", "Heals.", ItemType.MAGIC_ITEMS, Rarity.COMMON, 0.5);
        potion.setCampaignId(campaign.getId());
        Long itemId = catalogItemRepository.save(potion).getId();

        CatalogItemRequestDTO request = new CatalogItemRequestDTO();
        request.setDescription(Optional.of("Changed."));

        assertThat(catalogService.updateCatalogItem(campaign.getId(), dm.getId(), itemId, request).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        assertThat(catalogItemRepository.findById(itemId).orElseThrow().getDescription()).isEqualTo("Changed.");
    }
}
