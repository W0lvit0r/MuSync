package org.wolvitor.CharacterSheet.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.wolvitor.CharacterSheet.entities.CharacterPick;

import java.util.List;

public interface CharacterPickRepository extends JpaRepository<CharacterPick, Long> {

    List<CharacterPick> findByCharacter_IdOrderByIdAsc(Long characterId);
}
