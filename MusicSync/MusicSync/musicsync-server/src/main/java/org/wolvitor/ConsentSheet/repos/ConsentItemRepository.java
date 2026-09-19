package org.wolvitor.ConsentSheet.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.wolvitor.ConsentSheet.entities.ConsentItem;

import java.util.List;
import java.util.Optional;

@Repository
public interface ConsentItemRepository extends JpaRepository<ConsentItem, Long> {

    List<ConsentItem> findByCampaignIdOrderByOrderingAsc(Long campaignId);

    boolean existsByCampaignId(Long campaignId);

    Optional<ConsentItem> findByIdAndCampaignId(Long id, Long campaignId);

    Optional<ConsentItem> findFirstByCampaignIdOrderByOrderingDesc(Long campaignId);

    Optional<ConsentItem> findByCampaignIdAndNameIgnoreCase(Long campaignId, String name);
}
