package org.wolvitor.dtos.Classes;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AbilityPurpose;
import org.wolvitor.enums.ClassScope;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.RegainAt;
import org.wolvitor.enums.SelectionType;
import org.wolvitor.enums.SpellChoiceAccess;
import org.wolvitor.enums.UsesSource;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
public class FeatureDTO {
    private Long id;
    private int level;
    private String description;

    // Short display label (BE-1). Set via its setter, like requiresAttunement
    // on ActionDTO -- the hand-written constructor keeps the parameter list
    // callers use.
    private String name;

    // Legacy read alias: populated iff usesSource == FLAT && useRows is
    // empty (FeatureDtoMapper.legacyMaxUses), so the un-updated FE keeps
    // reading a flat count. Removed in the editor-parity epic (E2).
    private Integer maxUses;
    private RegainAt regainAt;
    private List<ActionDTO> actions;
    private List<PassiveDTO> passives;

    // Seeding spec D3: the uses formula (null/empty on a feature with no
    // uses of its own).
    private UsesSource usesSource;
    private Integer usesFlat;
    private Ability usesAbility;
    private Integer usesPerLevelMultiplier;
    private List<UseRowDTO> useRows = new ArrayList<>();

    // Subclasses spec D1/D4: set via setters, like name. options holds a
    // CHOICE's OPTION features; pickCounts is its step table.
    private FeatureKind kind;
    private List<FeatureDTO> options = new ArrayList<>();
    private List<PickCountRowDTO> pickCounts = new ArrayList<>();

    // Feats D7: a CHOICE's Selection fields (null / false / empty elsewhere).
    // A Selection nested under an option (D6) is in that option's options.
    private SelectionType selectionType;
    private AbilityPurpose abilityPurpose;
    private boolean allowRepeat;
    private List<Ability> abilities = new ArrayList<>();
    private Integer spellLevel;
    private Long spellClassId;

    // Seeding spec D4: a Proficiency Selection's category (null elsewhere).
    private ProficiencyCategory proficiencyCategory;

    // Character creation B2: a Proficiency Selection's allowed list (constant
    // names, or skill ids on a Skill Selection; both empty = anything of the
    // category), grant level (raw: null = FULL), class scope (raw: null = ANY)
    // and Expertise precondition.
    private List<String> allowedValues = new ArrayList<>();
    private List<Long> allowedSkillIds = new ArrayList<>();
    private ProficencyLevel proficiencyLevel;
    private ClassScope classScope;
    private boolean requiresProficiency;

    // Character creation B2b: a Proficiency Selection's second category (a
    // pick may be of either; null = one category) and an Ability Selection's
    // "also grants the saving throw" flag.
    private ProficiencyCategory secondProficiencyCategory;
    private boolean grantsSavingThrow;

    // Character creation B3a: a Spells Selection's filters (rituals only,
    // attack-roll spells only) and how its picks are available (raw: null =
    // ALWAYS; spellUses and spellRegainAt only with LIMITED).
    private boolean ritualOnly;
    private boolean attackRollOnly;
    private SpellChoiceAccess spellAccess;
    private Integer spellUses;
    private RegainAt spellRegainAt;

    // Hand-written instead of @AllArgsConstructor: keeps the parameter list
    // existing callers use; name is set via its setter.
    public FeatureDTO(Long id, int level, String description, Integer maxUses, RegainAt regainAt,
                       List<ActionDTO> actions, List<PassiveDTO> passives) {
        this.id = id;
        this.level = level;
        this.description = description;
        this.maxUses = maxUses;
        this.regainAt = regainAt;
        this.actions = actions;
        this.passives = passives;
    }
}
