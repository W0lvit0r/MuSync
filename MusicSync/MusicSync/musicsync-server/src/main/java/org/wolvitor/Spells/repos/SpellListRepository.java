package org.wolvitor.Spells.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.wolvitor.Spells.entities.SpellList;

import java.util.List;

@Repository
public interface SpellListRepository extends JpaRepository<SpellList, Long> {
    List<SpellList> findByCampaignId(Long campaignId);
    boolean existsByCampaignIdAndNameIgnoreCase(Long campaignId, String name);
}
