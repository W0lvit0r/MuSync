package org.wolvitor.CharacterSheet.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.wolvitor.CharacterSheet.entities.CharacterSpell;

import java.util.List;
import java.util.Optional;

public interface CharacterSpellRepository extends JpaRepository<CharacterSpell, Long> {
    List<CharacterSpell> findByCharacter_Id(Long characterId);
    Optional<CharacterSpell> findByCharacter_IdAndSpell_Id(Long characterId, Long spellId);
    boolean existsByCharacter_IdAndSpell_Id(Long characterId, Long spellId);
    boolean existsBySpell_Id(Long spellId);

    // Scoped lookup for the PUT upsert (prepareCharacterSpell): a
    // character may now have more than one row for the same spell -- one
    // per class it was prepared through -- so the plain
    // findByCharacter_IdAndSpell_Id above is no longer enough to find "the"
    // row to update.
    Optional<CharacterSpell> findByCharacter_IdAndSpell_IdAndCharacterClass_Id(
            Long characterId, Long spellId, Long characterClassId);
}
