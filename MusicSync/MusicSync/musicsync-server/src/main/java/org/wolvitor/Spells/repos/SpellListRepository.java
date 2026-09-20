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
    boolean existsByHomebrewClasses_Id(Long characterClassId);

    // The spellbook read (SpellbookAssembler): which of a character's
    // classes can reach which spells, in a query whose count does not grow
    // with the number of classes or the number of spells.
    //
    // Two queries rather than one because SpellList links to classes two
    // ways: joining both join tables in one query would multiply every
    // list's spells by its global class count TIMES its homebrew class
    // count. Two IN-clause queries have the same (constant) statement count
    // and no cross product. Both are skipped entirely by the caller when
    // its id set is empty, which also keeps an empty IN list out of the SQL.
    //
    // Scoped to the character's campaign: ClassDefinitions are global, so a
    // spell list another campaign's DM built for "Wizard" would otherwise
    // land in this character's available spells.
    @Query("""
            select distinct new org.wolvitor.Spells.repos.ClassSpellRow(globalClass.id, spell.id)
            from SpellList list
              join list.globalClasses globalClass
              join list.spells spell
            where list.campaignId = :campaignId
              and globalClass.id in :classDefinitionIds
            """)
    List<ClassSpellRow> findSpellIdsByGlobalClassIds(@Param("campaignId") Long campaignId,
                                                     @Param("classDefinitionIds") Collection<Long> classDefinitionIds);

    @Query("""
            select distinct new org.wolvitor.Spells.repos.ClassSpellRow(homebrewClass.id, spell.id)
            from SpellList list
              join list.homebrewClasses homebrewClass
              join list.spells spell
            where list.campaignId = :campaignId
              and homebrewClass.id in :characterClassIds
            """)
    List<ClassSpellRow> findSpellIdsByHomebrewClassIds(@Param("campaignId") Long campaignId,
                                                       @Param("characterClassIds") Collection<Long> characterClassIds);
}
