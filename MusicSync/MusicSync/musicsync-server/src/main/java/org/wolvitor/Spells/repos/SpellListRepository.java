package org.wolvitor.Spells.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.wolvitor.Spells.entities.SpellList;

import java.util.List;

@Repository
public interface SpellListRepository extends JpaRepository<SpellList, Long> {
    List<SpellList> findByCampaignId(Long campaignId);
    boolean existsByCampaignIdAndNameIgnoreCase(Long campaignId, String name);

    // Referential-integrity guards for the delete endpoints: a Spell or a
    // CharacterClass still sitting in one of the join tables can't be
    // deleted without a FK violation, so the services check first and
    // answer 409 instead of letting Postgres throw.
    boolean existsBySpells_Id(Long spellId);
    boolean existsByHomebrewClasses_Id(Long characterClassId);
}
