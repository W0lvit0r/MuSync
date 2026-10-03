package org.wolvitor.CharacterSheet.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.wolvitor.CharacterSheet.entities.CharacterPick;

public interface CharacterPickRepository extends JpaRepository<CharacterPick, Long> {

    // B3a S16: deleting a picked spell is a 409.
    boolean existsBySpell_Id(Long spellId);
}
