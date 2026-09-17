package org.wolvitor.CharacterSheet.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.wolvitor.CharacterSheet.entities.Character;

import java.util.List;

public interface CharacterRepository extends JpaRepository<Character, Long> {
    List<Character> findByCampaignIdAndOwnerId(Long campaignId, Long ownerId);
    List<Character> findByCampaignIdOrderByIdAsc(Long campaignId);
    List<Character> findByCampaignIdAndOwnerIdOrderByIdAsc(Long campaignId, Long ownerId);
}
