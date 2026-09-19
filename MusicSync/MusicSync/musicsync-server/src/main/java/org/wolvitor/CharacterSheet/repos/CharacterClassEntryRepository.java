package org.wolvitor.CharacterSheet.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.Classes.entities.Passive;

import java.util.List;

// Repository over character_classes -- one class entry a character has.
// Named "...EntryRepository", NOT CharacterClassRepository: that name is
// already taken by org.wolvitor.Classes.repos.CharacterClassRepository,
// which reposes over the CAMPAIGN class (table `classes`). Confusing the
// two produces code that compiles and is wrong.
public interface CharacterClassEntryRepository extends JpaRepository<Class, Long> {

    // Unlinked entries in one campaign whose parsed name matches, reached
    // through the owning character's campaign. Used to repair links when a
    // campaign class is created after the characters were imported.
    List<Class> findByCampaignClassIsNullAndNameIgnoreCaseAndCharacter_CampaignId(String name, Long campaignId);

    // A character's linked class entries (BE-4, MUSYNC-231): only entries
    // whose campaignClass is set contribute Feature actions -- an unlinked
    // entry (the common case; campaign classes are homebrew) contributes
    // nothing and is left out here rather than filtered later. Ordered by id
    // so the feature rows built from these entries are deterministic.
    List<Class> findByCharacter_IdAndCampaignClassIsNotNullOrderByIdAsc(Long characterId);

    // BE-4 fetches features+actions for the Battle-View; MUSYNC-257 needs
    // features+passives+conditionEffects for the Conditions view. Fetch-
    // joining campaignClass.features together with a second List collection
    // (feature.passives, or passive.conditionEffects) in the same query
    // throws MultipleBagFetchException -- confirmed empirically for both
    // combinations, since Feature.passives, CharacterClass.features and
    // Passive.conditionEffects are all un-ordered List collections and
    // switching any of them to Set would change CharacterActionService's
    // ordering guarantees (BE-4). This query stays to the one safe bag
    // (features); findPassivesWithConditionEffectsByFeatureIds below loads
    // the next two levels in one further query each -- see
    // InventoryListQueryCountTest.
    @Query("""
            select distinct entry from Class entry
              join fetch entry.campaignClass campaignClass
              left join fetch campaignClass.features feature
            where entry.character.id = :characterId
              and entry.campaignClass is not null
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
}
