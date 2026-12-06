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

    // Feats D7: how many of the campaign's spell lists of these classes hold
    // this spell -- a Spells Selection's class filter passes when > 0.
    @Query("""
            select count(list) from SpellList list
              join list.classes cls
              join list.spells spell
            where list.campaignId = :campaignId
              and cls.id in :classIds
              and spell.id = :spellId
            """)
    long countSpellOnClassLists(@Param("campaignId") Long campaignId,
                                @Param("classIds") Collection<Long> classIds,
                                @Param("spellId") Long spellId);

    // B3a S1: every (class, spell) pair of the campaign's own spell lists.
    @Query("""
            select distinct new org.wolvitor.Spells.repos.ClassSpellRow(cls.id, spell.id)
            from SpellList list
              join list.classes cls
              join list.spells spell
            where list.campaignId = :campaignId
            """)
    List<ClassSpellRow> findAllSpellIdsByCampaign(@Param("campaignId") Long campaignId);

    // B3a S1: the seeded standard class lists (class_spells), for these
    // classes. Global; no campaign scope.
    @Query("""
            select distinct new org.wolvitor.Spells.repos.ClassSpellRow(cls.id, spell.id)
            from Spell spell
              join spell.castingClasses cls
            where cls.id in :classIds
            """)
    List<ClassSpellRow> findSeededSpellIdsByClassIds(@Param("classIds") Collection<Long> classIds);

    // B3a S1: every seeded (class, spell) pair -- the member spell list.
    @Query("""
            select distinct new org.wolvitor.Spells.repos.ClassSpellRow(cls.id, spell.id)
            from Spell spell
              join spell.castingClasses cls
            """)
    List<ClassSpellRow> findAllSeededSpellIds();

    // B3a S1: is this spell on the seeded list of any of these classes.
    @Query("""
            select count(spell) from Spell spell
              join spell.castingClasses cls
            where cls.id in :classIds
              and spell.id = :spellId
            """)
    long countSeededOnClasses(@Param("classIds") Collection<Long> classIds, @Param("spellId") Long spellId);
}
