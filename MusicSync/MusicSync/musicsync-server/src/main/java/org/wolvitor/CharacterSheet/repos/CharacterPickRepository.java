package org.wolvitor.CharacterSheet.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.wolvitor.CharacterSheet.entities.CharacterPick;

import java.util.Collection;
import java.util.List;

public interface CharacterPickRepository extends JpaRepository<CharacterPick, Long> {

    // B3a S16: deleting a picked spell is a 409.
    boolean existsBySpell_Id(Long spellId);

    // Part C2: a background's picked part can't be deleted or narrowed.
    boolean existsBySelectionFeature_IdInOrOptionFeature_IdIn(Collection<Long> selectionIds, Collection<Long> optionIds);

    List<CharacterPick> findBySelectionFeature_Id(Long selectionId);
}
