package org.wolvitor.Inventory.repos;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.wolvitor.Inventory.entities.InventoryItem;

import java.util.List;
import java.util.Optional;

@Repository
public interface InventoryItemRepository extends JpaRepository<InventoryItem, Long> {
    boolean existsByCatalogItem_Id(Long catalogItemId);

    // The two list queries return entries whose whole item gets mapped
    // (inventory GET, every inventory change's response, the Party Inventory
    // and the character's actions). They join the item, its stats and their
    // bases into this query. Because the items are loaded by this query, each
    // @Fetch(SUBSELECT) collection below them (properties, damages, actions
    // and their damages, passives and their effects) then loads with one
    // statement for all listed items -- without the join, every item was
    // loaded on its own and so were its collections (InventoryListQueryCountTest).
    @EntityGraph(attributePaths = {"catalogItem", "catalogItem.armorStats", "catalogItem.armorStats.baseArmor",
            "catalogItem.weaponStats", "catalogItem.weaponStats.baseWeapon"})
    List<InventoryItem> findByCharacterIdOrderByIdAsc(Long characterId);

    @EntityGraph(attributePaths = {"catalogItem", "catalogItem.armorStats", "catalogItem.armorStats.baseArmor",
            "catalogItem.weaponStats", "catalogItem.weaponStats.baseWeapon"})
    List<InventoryItem> findByCampaignIdAndUserIdAndCharacterIdIsNullOrderByIdAsc(Long campaignId, Long userId);

    // A character's stack of an item: never a row its background granted.
    Optional<InventoryItem> findFirstByCharacterIdAndCatalogItem_IdAndStackableTrueAndFromBackgroundFalse(
            Long characterId, Long catalogItemId);
    List<InventoryItem> findByCharacterIdAndFromBackgroundTrue(Long characterId);
    // Party rows are never flagged: a moved row joins the party stack or loses its flag.
    Optional<InventoryItem> findFirstByCampaignIdAndUserIdAndCharacterIdIsNullAndCatalogItem_IdAndStackableTrue(
            Long campaignId, Long userId, Long catalogItemId);
    long countByCharacterIdAndAttunedTrue(Long characterId);
}
