package org.wolvitor.PotionCraft.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.wolvitor.PotionCraft.entities.PlayerIngredientHolding;
import org.wolvitor.enums.ItemType;

import java.util.List;
import java.util.Optional;

@Repository
public interface PlayerIngredientHoldingRepository extends JpaRepository<PlayerIngredientHolding, Long> {
    List<PlayerIngredientHolding> findByCampaignIdAndUserIdAndCatalogItem_ItemType(Long campaignId, Long userId, ItemType itemType);
    Optional<PlayerIngredientHolding> findByCampaignIdAndUserIdAndCatalogItem_Id(Long campaignId, Long userId, Long catalogItemId);
    boolean existsByCatalogItem_Id(Long catalogItemId);
}
