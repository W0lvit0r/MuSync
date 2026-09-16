package org.wolvitor.ConsentSheet.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.wolvitor.ConsentSheet.entities.ConsentSelection;

import java.util.List;
import java.util.Optional;

@Repository
public interface ConsentSelectionRepository extends JpaRepository<ConsentSelection, Long> {
    List<ConsentSelection> findByCampaignIdAndPlayerUserId(Long campaignId, Long playerUserId);
    Optional<ConsentSelection> findByCampaignIdAndPlayerUserIdAndTopicId(Long campaignId, Long playerUserId, Long topicId);
    List<ConsentSelection> findByCampaignId(Long campaignId);
}
