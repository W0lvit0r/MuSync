package org.wolvitor.CharacterSheet.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.wolvitor.CharacterSheet.entities.CharacterUseState;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CharacterUseStateRepository extends JpaRepository<CharacterUseState, Long> {

    List<CharacterUseState> findByCharacter_Id(Long characterId);

    Optional<CharacterUseState> findByCharacter_IdAndFeature_IdAndCharacterFeat_Id(Long characterId, Long featureId, Long characterFeatId);

    Optional<CharacterUseState> findByCharacter_IdAndFeature_IdAndCharacterFeatIsNull(Long characterId, Long featureId);

    Optional<CharacterUseState> findByCharacter_IdAndSpellEffect_IdAndCharacterFeat_Id(Long characterId, Long spellEffectId, Long characterFeatId);

    Optional<CharacterUseState> findByCharacter_IdAndSpellEffect_IdAndCharacterFeatIsNull(Long characterId, Long spellEffectId);

    // B3a: a picked spell's counter -- one row per pick (V40's unique indexes).
    Optional<CharacterUseState> findByCharacterPick_Id(Long characterPickId);

    Optional<CharacterUseState> findByCharacterFeatPick_Id(Long characterFeatPickId);

    void deleteByCharacter_IdAndIdIn(Long characterId, Collection<Long> ids);
}
