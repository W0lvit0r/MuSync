package org.wolvitor.dtos.CharacterSheet;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.dtos.Classes.FeatureDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.PreparedFormula;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CatalogSubclassDTO {
    private Long id;
    private String name;
    private boolean homebrew;
    private List<FeatureDTO> features;
    // B2b P3: the caster progression is set and not NONE.
    private boolean spellcaster;
    // B3b P4: the 20 rows the server enforces for the class with this
    // subclass -- per level the subclass's number, else the class's own; the
    // highest spell level from the subclass's progression when it has one
    // (0 on every row for an explicit "no casting"), else the class's. Empty
    // when the subclass has neither a progression nor a row of its own: the
    // client then uses the class's rows, which is the same thing.
    private List<CatalogSpellLimitDTO> spellLimits;
    private PreparedFormula preparedFormula;
    private Ability spellcastingAbility;
    // P1: the class whose spell list the subclass uses; null = the parent class's.
    private Long spellListClassId;
}
