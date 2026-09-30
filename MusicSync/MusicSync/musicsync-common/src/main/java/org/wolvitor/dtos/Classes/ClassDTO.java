package org.wolvitor.dtos.Classes;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.CasterProgression;
import org.wolvitor.enums.Die;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
public class ClassDTO {
    private Long id;
    // Null means a global (SRD) class -- read-only in DM Space.
    private Long campaignId;
    private String name;
    private List<FeatureDTO> features;

    // Nullable: null means the DM has never set a progression for this
    // homebrew class (CasterProgressionResolver treats that as NONE) --
    // never coerced to NONE here, so a caller can still tell "unset" from
    // "explicitly a non-caster" if it needs to.
    private CasterProgression casterProgression;

    // Rules data (class-model-merge): on a global class these come from the
    // SRD seed; on a homebrew class the DM edits them.
    private Die hitDie;
    private List<Ability> mainAbilities = new ArrayList<>();

    // Derived sheet values: the two saves a first-level character of this
    // class is proficient in (never null) and the ability its spells use.
    private List<Ability> savingThrowProficiencies = new ArrayList<>();
    private Ability spellcastingAbility;

    // The global class this homebrew class stands in for, or null.
    private Long replacesClassId;

    private List<ClassSpellBudgetRowDTO> budgets = new ArrayList<>();

    // Hand-written rather than @AllArgsConstructor: this 4-arg shape is
    // relied on by many existing callers (ClassManagementService and its
    // tests), and widening it to 5 args would break every one of them. New
    // fields are set with setters -- same pattern as CharacterClass.java.
    public ClassDTO(Long id, Long campaignId, String name, List<FeatureDTO> features) {
        this.id = id;
        this.campaignId = campaignId;
        this.name = name;
        this.features = features;
    }
}
