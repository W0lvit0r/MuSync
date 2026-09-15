package org.wolvitor.Spells.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.wolvitor.Spells.entities.Spell;

import java.util.List;

@Repository
public interface SpellRepository extends JpaRepository<Spell, Long> {
    boolean existsByCampaignIdAndNameIgnoreCase(Long campaignId, String name);
    boolean existsByCampaignIdIsNullAndNameIgnoreCase(String name);
    List<Spell> findByCampaignIdIsNullOrCampaignId(Long campaignId);
}
