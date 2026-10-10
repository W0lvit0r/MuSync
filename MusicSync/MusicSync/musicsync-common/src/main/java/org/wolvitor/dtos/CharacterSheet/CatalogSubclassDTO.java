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
    // B3b P4: the subclass's own 20 rows when it casts on its own, else empty.
    private List<CatalogSpellLimitDTO> spellLimits;
    private PreparedFormula preparedFormula;
    private Ability spellcastingAbility;
    // P1: the class whose spell list the subclass uses; null = the parent class's.
    private Long spellListClassId;
}
