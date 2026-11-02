package org.wolvitor.Inventory.repos;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.wolvitor.Inventory.entities.InventoryItem;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.common.repos.CatalogItemRepository;
import org.wolvitor.enums.ItemType;
import org.wolvitor.enums.Rarity;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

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
    void savesTheCharacterAttunementAndStackingFlags() {
        CatalogItem ring = catalogItemRepository.save(
                new CatalogItem(null, "Ring of Warning", null, ItemType.MAGIC_ITEMS, Rarity.UNCOMMON, 0.1));
        InventoryItem entry = new InventoryItem(null, 1L, 10L, ring, 1);
        entry.setCharacterId(7L);
        entry.setAttuned(true);
        entry.setStackable(false);

        InventoryItem found = inventoryItemRepository.findById(inventoryItemRepository.save(entry).getId()).orElseThrow();

        assertThat(found.getCharacterId()).isEqualTo(7L);
        assertThat(found.isAttuned()).isTrue();
        assertThat(found.isStackable()).isFalse();
        assertThat(new InventoryItem(null, 1L, 10L, ring, 1).isStackable()).isTrue();
    }

    @Test
    void forCharacterBuildsACharacterEntryThatStacksOnlyForNonAttunableItems() {
        CatalogItem torch = new CatalogItem(null, "Torch", null, ItemType.GEAR, Rarity.COMMON, 1.0);
        CatalogItem ring = new CatalogItem(null, "Ring", null, ItemType.MAGIC_ITEMS, Rarity.RARE, 0.1);
        ring.setAttunable(true);

        InventoryItem torches = InventoryItem.forCharacter(1L, 10L, 7L, torch, 5);
        InventoryItem ringCopy = InventoryItem.forCharacter(1L, 10L, 7L, ring, 1);

        assertThat(torches.getCampaignId()).isEqualTo(1L);
        assertThat(torches.getUserId()).isEqualTo(10L);
        assertThat(torches.getCharacterId()).isEqualTo(7L);
        assertThat(torches.getQuantity()).isEqualTo(5);
        assertThat(torches.isStackable()).isTrue();
        assertThat(torches.isAttuned()).isFalse();
        assertThat(ringCopy.isStackable()).isFalse();
    }

    @Test
    void findsACharactersEntriesAndStacks() {
        CatalogItem torch = catalogItemRepository.save(new CatalogItem(null, "Torch", null, ItemType.GEAR, Rarity.COMMON, 1.0));
        CatalogItem ring = catalogItemRepository.save(new CatalogItem(null, "Ring", null, ItemType.MAGIC_ITEMS, Rarity.RARE, 0.1));
        InventoryItem torches = new InventoryItem(null, 1L, 10L, torch, 5);
        torches.setCharacterId(7L);
        InventoryItem ringCopy = new InventoryItem(null, 1L, 10L, ring, 1);
        ringCopy.setCharacterId(7L);
        ringCopy.setStackable(false);
        ringCopy.setAttuned(true);
        InventoryItem otherCharacter = new InventoryItem(null, 1L, 10L, torch, 1);
        otherCharacter.setCharacterId(8L);
        InventoryItem party = new InventoryItem(null, 1L, InventoryItem.PARTY_USER_ID, torch, 2);
        inventoryItemRepository.saveAll(List.of(torches, ringCopy, otherCharacter, party));

        assertThat(inventoryItemRepository.findByCharacterIdOrderByIdAsc(7L))
                .extracting(InventoryItem::getId).containsExactly(torches.getId(), ringCopy.getId());
        assertThat(inventoryItemRepository.findFirstByCharacterIdAndCatalogItem_IdAndStackableTrueAndFromBackgroundFalse(7L, torch.getId()))
                .contains(torches);
        assertThat(inventoryItemRepository.findFirstByCharacterIdAndCatalogItem_IdAndStackableTrueAndFromBackgroundFalse(7L, ring.getId()))
                .isEmpty();
        torches.setFromBackground(true);
        inventoryItemRepository.saveAndFlush(torches);
        assertThat(inventoryItemRepository.findFirstByCharacterIdAndCatalogItem_IdAndStackableTrueAndFromBackgroundFalse(7L, torch.getId()))
                .isEmpty();
        assertThat(inventoryItemRepository.findByCharacterIdAndFromBackgroundTrue(7L)).containsExactly(torches);
        assertThat(inventoryItemRepository.countByCharacterIdAndAttunedTrue(7L)).isEqualTo(1);
        assertThat(inventoryItemRepository.findByCampaignIdAndUserIdAndCharacterIdIsNullOrderByIdAsc(1L, InventoryItem.PARTY_USER_ID))
                .containsExactly(party);
        assertThat(inventoryItemRepository.findFirstByCampaignIdAndUserIdAndCharacterIdIsNullAndCatalogItem_IdAndStackableTrue(
                1L, InventoryItem.PARTY_USER_ID, torch.getId())).contains(party);
    }
}
