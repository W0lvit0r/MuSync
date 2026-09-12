package org.wolvitor.CharacterSheet.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.wolvitor.CharacterSheet.entities.Character;

public interface CharacterRepository extends JpaRepository<Character, Long> {
}
