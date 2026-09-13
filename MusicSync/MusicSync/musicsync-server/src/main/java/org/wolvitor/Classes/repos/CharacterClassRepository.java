package org.wolvitor.Classes.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.wolvitor.Classes.entities.CharacterClass;

import java.util.List;

@Repository
public interface CharacterClassRepository extends JpaRepository<CharacterClass, Long> {
    List<CharacterClass> findByCampaignId(Long campaignId);
    boolean existsByCampaignIdAndNameIgnoreCase(Long campaignId, String name);
}
