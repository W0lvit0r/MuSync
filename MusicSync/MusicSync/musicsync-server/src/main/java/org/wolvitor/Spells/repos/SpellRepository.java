package org.wolvitor.Spells.repos;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;
import org.wolvitor.Spells.entities.Spell;

import java.util.List;
import java.util.Optional;

@Repository
public interface SpellRepository extends JpaRepository<Spell, Long>, JpaSpecificationExecutor<Spell> {
    boolean existsByCampaignIdAndNameIgnoreCase(Long campaignId, String name);
    boolean existsByCampaignIdIsNullAndNameIgnoreCase(String name);
    Optional<Spell> findByCampaignIdIsNullAndNameIgnoreCase(String name);
    List<Spell> findByCampaignIdIsNullOrCampaignId(Long campaignId, Sort sort);
}
