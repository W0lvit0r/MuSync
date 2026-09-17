package org.wolvitor.Inventory.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.wolvitor.Inventory.entities.InventoryItem;

import java.util.List;
import java.util.Optional;

@Repository
public interface InventoryItemRepository extends JpaRepository<InventoryItem, Long> {
    List<InventoryItem> findByCampaignIdAndUserId(Long campaignId, Long userId);
    Optional<InventoryItem> findByCampaignIdAndUserIdAndCatalogItem_Id(Long campaignId, Long userId, Long catalogItemId);
    boolean existsByCatalogItem_Id(Long catalogItemId);
}
