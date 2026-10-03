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

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
public class FeatureRequestDTO {
    private Integer level;
    private String description;

    // Short display label (BE-1). Set via its setter, like requiresAttunement
    // on ActionRequestDTO -- the hand-written constructor keeps the
    // parameter list callers use.
    private String name;

    // Legacy shape: maxUses (+ regainAt) means (FLAT, that value). Sending
    // maxUses together with any of the five formula fields below is a 400
    // (FeatureTreeOperations.validateUses) -- back-compat for the
    // un-updated FE until the editor-parity epic switches it to the formula
    // fields.
    private Integer maxUses;
    private RegainAt regainAt;

    // Seeding spec D3: the uses formula. Set via setters, like the legacy
    // fields above; validated together with them by
    // FeatureTreeOperations.validateUses.
    private UsesSource usesSource;
    private Integer usesFlat;
    private Ability usesAbility;
    private Integer usesPerLevelMultiplier;
    private List<UseRowDTO> useRows;

    // Explicit "remove this feature's uses" on an edit. The I3 guard in
    // FeatureTreeOperations.editFeature rejects an edit of a formula-based
    // feature that sends no uses fields (so a legacy-only client can't
    // silently downgrade it) -- which left a DM no shape that removes such
    // uses. true must come with no uses field at all (a 400 otherwise);
    // null/false changes nothing.
    private Boolean clearUses;

    // Subclasses spec D1/D4: set via setters, like name. kind is required
    // (A5); pickCounts only on a CHOICE (A6).
    private FeatureKind kind;
    private List<PickCountRowDTO> pickCounts;

    // Feats D7/D22: the Selection fields of a CHOICE. selectionType is
    // optional and means OPTIONS when absent, so the class and species
    // editors keep working unchanged; it is fixed at creation. Ignored for
    // every other kind.
    private SelectionType selectionType;
    private AbilityPurpose abilityPurpose;
    private Boolean allowRepeat;
    private List<Ability> abilities;
    private Integer spellLevel;
    private Long spellClassId;

    // Seeding spec D4: a Proficiency Selection's category (SKILL or
    // LANGUAGE). Ignored for every other selectionType.
    private ProficiencyCategory proficiencyCategory;

    // Character creation B2: the allowed list, grant level, class scope and
    // Expertise precondition of a Proficiency Selection. Like the other
    // Selection fields, a create/update body replaces all of them (absent =
    // cleared).
    private List<String> allowedValues;
    private List<Long> allowedSkillIds;
    private ProficencyLevel proficiencyLevel;
    private ClassScope classScope;
    private Boolean requiresProficiency;

    // Character creation B2b: a Proficiency Selection's second category and
    // an Ability Selection's saving-throw grant. Replaced like the fields
    // above (absent = cleared).
    private ProficiencyCategory secondProficiencyCategory;
    private Boolean grantsSavingThrow;

    // Character creation B3a: a Spells Selection's filters and availability.
    // Replaced like the fields above (absent = cleared).
    private Boolean ritualOnly;
    private Boolean attackRollOnly;
    private SpellChoiceAccess spellAccess;
    private Integer spellUses;
    private RegainAt spellRegainAt;

    // Hand-written instead of @AllArgsConstructor: keeps the parameter list
    // existing callers use; name is set via its setter.
    public FeatureRequestDTO(Integer level, String description, Integer maxUses, RegainAt regainAt) {
        this.level = level;
        this.description = description;
        this.maxUses = maxUses;
        this.regainAt = regainAt;
    }
}
