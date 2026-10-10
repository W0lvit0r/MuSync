package org.wolvitor.Classes.startup;

import org.wolvitor.Classes.startup.SeedFeatureParts.SeedAction;
import org.wolvitor.Classes.startup.SeedFeatureParts.SeedPassive;
import org.wolvitor.Classes.startup.SeedFeatureParts.Uses;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AbilityPurpose;
import org.wolvitor.enums.CasterProgression;
import org.wolvitor.enums.ClassScope;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.RegainAt;
import org.wolvitor.enums.SelectionType;
import org.wolvitor.enums.SpellChoiceAccess;

import java.util.List;

// The whole content of musicsync-server/src/main/resources/seed/srd-subclasses.json,
// written by curation/subclasses/build-seed.mjs and applied by
// SrdSubclassSeedApplier (umbrella seeding spec, E5). `version` goes up by one
// on every content change; SeedState ("srd-subclasses") records the last
// version applied.
//
// Feature levels are CLASS levels, never below the parent class's Subclass
// Selection level (subclasses spec D6). A subclass has no description column:
// its features are its content.
public record SeedSubclassFile(int version, String generatedAt, String source, List<Entry> entries) {

    // `parentClass` is a global class source key. `casterProgression` and
    // `budgets` are set for the third casters only (seeding spec D5), and so
    // is `spellcastingAbility` (derived-sheet-values A9: INT for both).
    // `spellListClass` (character creation B3b, plan P1) is the global class
    // source key of the list such a subclass casts from; the key is absent
    // for every other subclass.
    public record Entry(String sourceKey, String name, String parentClass, boolean srd,
                        CasterProgression casterProgression, Ability spellcastingAbility,
                        String spellListClass, List<Budget> budgets, List<SeedFeature> features) {
    }

    public record Budget(int level, Integer cantripsKnown, Integer spellsKnown) {
    }

    public record SeedFeature(String sourceKey, String name, int level, FeatureKind kind, String description,
                              Uses uses, Selection selection, List<SeedOption> options, List<SeedAction> actions,
                              List<SeedPassive> passives, String curationNote) {
    }

    // The last five are the PROFICIENCY choice properties (character
    // creation B2), as in SeedClassFeatureFile.Selection; `classScope` is
    // always null here (class features only). `spellClass` (a global class
    // source key, or null) and the last five are the SPELLS choice settings
    // (B3a), as in SeedClassFeatureFile.Selection.
    public record Selection(SelectionType type, ProficiencyCategory proficiencyCategory, List<Ability> abilities,
                            AbilityPurpose abilityPurpose, boolean allowRepeat, Integer spellLevel,
                            String spellClass, List<PickCount> pickCounts, List<String> allowedValues,
                            List<String> allowedSkills, ProficencyLevel proficiencyLevel, ClassScope classScope,
                            boolean requiresProficiency, boolean ritualOnly, boolean attackRollOnly,
                            SpellChoiceAccess spellAccess, Integer spellUses, RegainAt spellRegainAt) {
    }

    public record PickCount(int level, int picks) {
    }

    public record SeedOption(String sourceKey, String name, String description, Uses uses,
                             List<SeedAction> actions, List<SeedPassive> passives) {
    }
}
