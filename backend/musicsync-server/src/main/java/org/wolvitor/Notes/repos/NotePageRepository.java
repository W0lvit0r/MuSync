package org.wolvitor.Notes.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.wolvitor.Notes.entities.NotePage;
import org.wolvitor.enums.NoteVisibility;

import java.util.List;

@Repository
public interface NotePageRepository extends JpaRepository<NotePage, Long> {
    List<NotePage> findByCampaignIdAndOwnerId(Long campaignId, Long ownerId);
    List<NotePage> findByCampaignIdAndVisibility(Long campaignId, NoteVisibility visibility);
    List<NotePage> findByCampaignIdAndOwnerIdAndParentPageId(Long campaignId, Long ownerId, Long parentPageId);
    List<NotePage> findByParentPageId(Long parentPageId);
}
