package org.wolvitor.Spells.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.wolvitor.Spells.entities.SpellList;

import java.util.Collection;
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
    boolean existsByClasses_Id(Long classId);

    // The spellbook read (SpellbookAssembler): which of a character's
    // classes can reach which spells, in one query whose count does not
    // grow with the number of classes or the number of spells. The caller
    // skips it when its id set is empty, which also keeps an empty IN list
    // out of the SQL.
    //
    // Scoped to the character's campaign: global classes are shared, so a
    // spell list another campaign's DM built for "Wizard" would otherwise
    // land in this character's available spells.
    @Query("""
            select distinct new org.wolvitor.Spells.repos.ClassSpellRow(cls.id, spell.id)
            from SpellList list
              join list.classes cls
              join list.spells spell
            where list.campaignId = :campaignId
              and cls.id in :classIds
            """)
    List<ClassSpellRow> findSpellIdsByClassIds(@Param("campaignId") Long campaignId,
                                               @Param("classIds") Collection<Long> classIds);

    // Feats D7: how many of the campaign's spell lists of this class hold
    // this spell -- a Spells Selection's class filter passes when > 0.
    @Query("""
            select count(list) from SpellList list
              join list.classes cls
              join list.spells spell
            where list.campaignId = :campaignId
              and cls.id = :classId
              and spell.id = :spellId
            """)
    long countSpellOnClassList(@Param("campaignId") Long campaignId,
                               @Param("classId") Long classId,
                               @Param("spellId") Long spellId);
}
