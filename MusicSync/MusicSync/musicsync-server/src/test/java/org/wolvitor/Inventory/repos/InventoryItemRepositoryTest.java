package org.wolvitor.Inventory.repos;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.wolvitor.Inventory.entities.InventoryItem;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.common.repos.CatalogItemRepository;
import org.wolvitor.enums.ItemType;
import org.wolvitor.enums.Rarity;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
class InventoryItemRepositoryTest {

    @Autowired
    private InventoryItemRepository inventoryItemRepository;

    @Autowired
    private CatalogItemRepository catalogItemRepository;

    @Test
    void savesAndFindsInventoryItemWithCatalogItem() {
        CatalogItem sword = catalogItemRepository.save(
                new CatalogItem(null, "Longsword", "A basic steel longsword.", ItemType.GEAR, Rarity.COMMON, 3.0));

        InventoryItem item = new InventoryItem(null, 1L, 10L, sword, 2);
        InventoryItem saved = inventoryItemRepository.save(item);
        Optional<InventoryItem> found = inventoryItemRepository.findById(saved.getId());

        assertThat(found).isPresent();
        assertThat(found.get().getCampaignId()).isEqualTo(1L);
        assertThat(found.get().getUserId()).isEqualTo(10L);
        assertThat(found.get().getCatalogItem().getName()).isEqualTo("Longsword");
        assertThat(found.get().getQuantity()).isEqualTo(2);
    }

    @Test
    void findByCampaignIdAndUserIdReturnsOnlyThatUsersItems() {
        CatalogItem sword = catalogItemRepository.save(
                new CatalogItem(null, "Longsword", null, ItemType.GEAR, Rarity.COMMON, 3.0));
        CatalogItem shield = catalogItemRepository.save(
                new CatalogItem(null, "Shield", null, ItemType.GEAR, Rarity.COMMON, 6.0));

        inventoryItemRepository.save(new InventoryItem(null, 1L, 10L, sword, 1));
        inventoryItemRepository.save(new InventoryItem(null, 1L, 10L, shield, 1));
        inventoryItemRepository.save(new InventoryItem(null, 1L, 20L, sword, 1));
        inventoryItemRepository.save(new InventoryItem(null, 2L, 10L, sword, 1));

        List<InventoryItem> result = inventoryItemRepository.findByCampaignIdAndUserId(1L, 10L);

        assertThat(result).hasSize(2);
        assertThat(result).extracting(i -> i.getCatalogItem().getName())
                .containsExactlyInAnyOrder("Longsword", "Shield");
    }

    @Test
    void partyUserIdZeroIsQueriedLikeAnyOtherUser() {
        CatalogItem sword = catalogItemRepository.save(
                new CatalogItem(null, "Longsword", null, ItemType.GEAR, Rarity.COMMON, 3.0));
        inventoryItemRepository.save(new InventoryItem(null, 1L, InventoryItem.PARTY_USER_ID, sword, 3));

        List<InventoryItem> result = inventoryItemRepository.findByCampaignIdAndUserId(1L, InventoryItem.PARTY_USER_ID);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getQuantity()).isEqualTo(3);
    }

    @Test
    void findByCampaignIdAndUserIdAndCatalogItemIdReturnsSingleMatch() {
        CatalogItem sword = catalogItemRepository.save(
                new CatalogItem(null, "Longsword", null, ItemType.GEAR, Rarity.COMMON, 3.0));
        inventoryItemRepository.save(new InventoryItem(null, 1L, 10L, sword, 4));

        Optional<InventoryItem> found = inventoryItemRepository
                .findByCampaignIdAndUserIdAndCatalogItem_Id(1L, 10L, sword.getId());

        assertThat(found).isPresent();
        assertThat(found.get().getQuantity()).isEqualTo(4);
    }

    @Test
    void rejectsDuplicateCampaignUserCatalogItemTriple() {
        CatalogItem sword = catalogItemRepository.save(
                new CatalogItem(null, "Longsword", null, ItemType.GEAR, Rarity.COMMON, 3.0));
        inventoryItemRepository.saveAndFlush(new InventoryItem(null, 1L, 10L, sword, 1));

        InventoryItem duplicate = new InventoryItem(null, 1L, 10L, sword, 5);

        assertThatThrownBy(() -> inventoryItemRepository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rejectsDuplicatePartyRowsForSameCatalogItem() {
        CatalogItem sword = catalogItemRepository.save(
                new CatalogItem(null, "Longsword", null, ItemType.GEAR, Rarity.COMMON, 3.0));
        inventoryItemRepository.saveAndFlush(new InventoryItem(null, 1L, InventoryItem.PARTY_USER_ID, sword, 1));

        InventoryItem duplicateParty = new InventoryItem(null, 1L, InventoryItem.PARTY_USER_ID, sword, 5);

        assertThatThrownBy(() -> inventoryItemRepository.saveAndFlush(duplicateParty))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
