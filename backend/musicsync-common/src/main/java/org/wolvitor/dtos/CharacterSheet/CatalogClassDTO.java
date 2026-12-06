package org.wolvitor.dtos.CharacterSheet;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.dtos.Classes.FeatureDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.Die;
import org.wolvitor.enums.PreparedFormula;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
public class CatalogClassDTO {
    private Long id;
    private String name;
    private boolean homebrew;
    private Die hitDie;
    // Level of the Subclass Selection feature; null when the class has none.
    private Integer subclassChoiceLevel;
    private List<FeatureDTO> features;
    private List<CatalogSubclassDTO> subclasses;
    // For a global class: this campaign's homebrew class that replaces it
    // (amended P2). Listed so existing links stay valid; not offered for new picks.
    private Long replacedById;
    // B2b P3: the caster progression is set and not NONE.
    private boolean spellcaster;
    // B3b P4: 20 rows (level 1..20) when the class casts on its own, else empty.
    private List<CatalogSpellLimitDTO> spellLimits;
    private PreparedFormula preparedFormula;
    // The class's own spellcasting ability (an imported row's override is not here).
    private Ability spellcastingAbility;
}
