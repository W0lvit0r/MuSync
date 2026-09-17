package org.wolvitor.common.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.enums.ItemCategory;
import org.wolvitor.enums.ItemType;

import java.util.List;
import java.util.Optional;

@Repository
public interface CatalogItemRepository extends JpaRepository<CatalogItem, Long> {

    // Fetch-joins the stats and their bases: without it, every listed item
    // costs extra queries for its one-to-one stats.
    @Query("SELECT c FROM CatalogItem c " +
            "LEFT JOIN FETCH c.armorStats a LEFT JOIN FETCH a.baseArmor " +
            "LEFT JOIN FETCH c.weaponStats w LEFT JOIN FETCH w.baseWeapon " +
            "WHERE (c.campaignId IS NULL OR c.campaignId = :campaignId) " +
            "AND (:category IS NULL OR c.category = :category) " +
            "AND (:itemType IS NULL OR c.itemType = :itemType)")
    List<CatalogItem> findVisibleToCampaign(@Param("campaignId") Long campaignId,
                                            @Param("category") ItemCategory category,
                                            @Param("itemType") ItemType itemType);

    Optional<CatalogItem> findFirstByNameAndCampaignIdIsNullOrderByIdAsc(String name);

    // Weapon items whose generated attack Action doesn't exist yet
    // (e.g. the globally seeded weapons) -- see WeaponAttackActionBackfill.
    @Query("SELECT c FROM CatalogItem c WHERE c.category = :category AND c.weaponStats IS NOT NULL " +
            "AND NOT EXISTS (SELECT a.id FROM Action a WHERE a.catalogItem = c AND a.weaponAttack = true)")
    List<CatalogItem> findByCategoryWithoutWeaponAttack(@Param("category") ItemCategory category);
}
