package org.wolvitor.common.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.enums.ItemCategory;

import java.util.List;

@Repository
public interface CatalogItemRepository extends JpaRepository<CatalogItem, Long> {

    @Query("SELECT c FROM CatalogItem c WHERE (c.campaignId IS NULL OR c.campaignId = :campaignId) " +
            "AND (:category IS NULL OR c.category = :category)")
    List<CatalogItem> findVisibleToCampaign(@Param("campaignId") Long campaignId, @Param("category") ItemCategory category);
}
