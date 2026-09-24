package org.wolvitor.CharacterSheet.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.wolvitor.CharacterSheet.entities.CharacterFeatPick;

import java.util.Collection;
import java.util.List;

public interface CharacterFeatPickRepository extends JpaRepository<CharacterFeatPick, Long> {

    // D20: a part can't be deleted while a pick references it or anything
    // inside it. Pass the same id set twice.
    boolean existsBySelectionFeature_IdInOrOptionFeature_IdIn(Collection<Long> selectionIds,
                                                            Collection<Long> optionIds);

    // D20: the picks an edit of a Selection could strand.
    List<CharacterFeatPick> findBySelectionFeature_Id(Long selectionId);

    // D20: deleting a picked spell is a 409.
    boolean existsBySpell_Id(Long spellId);
}
