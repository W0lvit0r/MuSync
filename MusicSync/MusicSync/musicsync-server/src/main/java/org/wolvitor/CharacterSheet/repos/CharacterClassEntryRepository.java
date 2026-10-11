package org.wolvitor.CharacterSheet.repos;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.Classes.entities.Passive;

import java.util.List;

// Repository over character_classes -- one class entry a character has.
// Named "...EntryRepository", NOT CharacterClassRepository: that name is
// already taken by org.wolvitor.Classes.repos.CharacterClassRepository,
// which reposes over the class itself (table `classes`, global or
// homebrew). Confusing the two produces code that compiles and is wrong.
public interface CharacterClassEntryRepository extends JpaRepository<Class, Long> {

    // Unlinked entries in one campaign whose parsed name matches, reached
    // through the owning character's campaign. Used to repair links when a
    // campaign class is created after the characters were imported.
    List<Class> findByLinkedClassIsNullAndNameIgnoreCaseAndCharacter_CampaignId(String name, Long campaignId);

    // How many character entries use a class (D6: deleting a used class is
    // blocked, and the 409 names this count).
    long countByLinkedClass_Id(Long classId);

    // How many character entries use a subclass (D13: deleting a used
    // subclass is a 409 naming this count).
    long countByLinkedSubclass_Id(Long subclassId);

    // Entries of a class that have a subclass linked -- the ones a change to
    // the class's effective set could strand (SubclassCatalog
    // .effectiveSetChangeProblem, rule (c)). Only the linked subclass's id is
    // read, which a LAZY proxy answers without loading it.
    List<Class> findByLinkedClass_IdAndLinkedSubclassIsNotNull(Long classId);

    // DM-Space class-entry assignment list (class-model-merge Task 5): every
    // entry of a campaign's characters, with the display name each one
    // needs (Class.displayName() reads linkedClass.getName()) and the
    // character it belongs to. Both are plain @ManyToOne, so without this
    // entity graph a derived query alone lazy-loads each one per row --
    // confirmed by ClassEntryAssignmentServiceQueryCountTest, which fails
    // without it (statement count grows with entry count) and passes with
    // it (constant regardless of entry count). linkedSubclass (D12) is a
    // LAZY @ManyToOne whose name the DTO reads, so it rides the same graph.
    @EntityGraph(attributePaths = {"character", "linkedClass", "linkedSubclass"})
    List<Class> findByCharacter_CampaignIdOrderByIdAsc(Long campaignId);

    // A character's linked class entries (BE-4, MUSYNC-231): only entries
    // whose linkedClass is set contribute Feature actions -- an unlinked
    // entry contributes nothing and is left out here rather than filtered
    // later. Ordered by id so the feature rows built from these entries are
    // deterministic. linkedSubclass (a LAZY to-one) is fetched with the
    // entries, so its features (D17) load in one SUBSELECT rather than a
    // proxy initialisation per entry.
    @EntityGraph(attributePaths = {"linkedSubclass"})
    List<Class> findByCharacter_IdAndLinkedClassIsNotNullOrderByIdAsc(Long characterId);

    // BE-4 fetches features+actions for the Battle-View; MUSYNC-257 needs
    // features+passives+conditionEffects for the Conditions view. Fetch-
    // joining linkedClass.features together with a second List collection
    // (feature.passives, or passive.conditionEffects) in the same query
    // throws MultipleBagFetchException -- confirmed empirically for both
    // combinations, since Feature.passives, CharacterClass.features and
    // Passive.conditionEffects are all un-ordered List collections and
    // switching any of them to Set would change CharacterActionService's
    // ordering guarantees (BE-4). This query stays to the one safe bag
    // (features); findPassivesWithConditionEffectsByFeatureIds below loads
    // the next two levels in one further query each -- see
    // InventoryListQueryCountTest. linkedSubclass is a to-one, so fetching it
    // here adds no bag; its features come in one SUBSELECT (D17, A3).
    @Query("""
            select distinct entry from Class entry
              join fetch entry.linkedClass linkedClass
              left join fetch entry.linkedSubclass
              left join fetch linkedClass.features feature
            where entry.character.id = :characterId
              and entry.linkedClass is not null
            order by entry.id asc
            """)
    List<Class> findLinkedEntriesWithConditionEffects(@Param("characterId") Long characterId);

    // Second half of the same fetch, split to dodge MultipleBagFetchException
    // (see above). Keyed by the feature ids from the query above -- rather
    // than by passive ids -- so this always runs exactly once whether or not
    // any of those features actually has a passive: keying by passive ids
    // would skip the round trip entirely when there are none, making a
    // feature-less-of-passives class entry cheaper than one with passives
    // instead of the same cost.
    @Query("""
            select distinct passive from Passive passive
              left join fetch passive.conditionEffects
            where passive.feature.id in :featureIds
            """)
    List<Passive> findPassivesWithConditionEffectsByFeatureIds(@Param("featureIds") List<Long> featureIds);

    // Species D8 / A3: the character's total level over every class entry,
    // linked or not; null levels count as 0.
    @Query("select coalesce(sum(e.level), 0) from Class e where e.character.id = :characterId")
    long sumLevelsByCharacterId(@Param("characterId") Long characterId);

    // The spellbook read (SpellbookAssembler): every class entry a
    // character has, with what the spellbook needs off each of them -- the
    // spell_classes rows (ability, imported DC/ToHit) and the linked class
    // (caster progression, budget rows, spell lists). replacesClass is
    // fetched too because SpellBudgetCalculator reads rulesKey(), which
    // touches it; leaving it lazy would add a query per replacing class.
    // linkedSubclass (I5) is fetched too: SpellbookAssembler.resolveBudget
    // reads entry.getLinkedSubclass() for EVERY caster entry to select its
    // subclass-scoped budget row, and that's a to-one, so fetching it here
    // adds no bag (no MultipleBagFetchException risk) -- without it, that
    // read would lazy-load once per entry instead of riding this one query,
    // exactly the N+1 SpellbookQueryCountTest's constant-statement-count
    // assertion exists to catch.
    //
    // Unfiltered, unlike findByCharacter_IdAndLinkedClassIsNotNull...: an
    // unlinked entry is still what SpellSlotCalculator needs to see to tell
    // a single-class caster from a multiclassed one. Only one bag is
    // fetched (spellcasting); the others are to-ones, so no
    // MultipleBagFetchException.
    @Query("""
            select distinct entry from Class entry
              left join fetch entry.spellcasting
              left join fetch entry.linkedClass linkedClass
              left join fetch linkedClass.replacesClass
              left join fetch entry.linkedSubclass linkedSubclass
              left join fetch linkedSubclass.spellListClass spellListClass
              left join fetch spellListClass.replacesClass
            where entry.character.id = :characterId
            order by entry.id asc
            """)
    List<Class> findEntriesWithSpellcasting(@Param("characterId") Long characterId);
}
