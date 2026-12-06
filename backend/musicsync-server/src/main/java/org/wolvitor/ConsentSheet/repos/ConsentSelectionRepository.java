package org.wolvitor.ConsentSheet.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import org.wolvitor.ConsentSheet.entities.ConsentSelection;

import java.util.List;
import java.util.Optional;

@Repository
public interface ConsentSelectionRepository extends JpaRepository<ConsentSelection, Long> {
    List<ConsentSelection> findByCampaignIdAndPlayerUserId(Long campaignId, Long playerUserId);
    Optional<ConsentSelection> findByCampaignIdAndPlayerUserIdAndTopicId(Long campaignId, Long playerUserId, Long topicId);
    Optional<ConsentSelection> findByCampaignIdAndPlayerUserIdAndItemId(Long campaignId, Long playerUserId, Long itemId);
    List<ConsentSelection> findByCampaignId(Long campaignId);

    // Hard delete, per MUSYNC-243: removing a ConsentItem removes every
    // player's answer for it.
    @Modifying
    @Transactional
    void deleteByItemId(Long itemId);
}
