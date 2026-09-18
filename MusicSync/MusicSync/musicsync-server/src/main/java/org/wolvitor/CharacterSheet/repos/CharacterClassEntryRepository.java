package org.wolvitor.CharacterSheet.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.wolvitor.CharacterSheet.entities.Class;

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
}
