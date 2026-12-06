package org.wolvitor.Classes.startup;

import org.wolvitor.Classes.startup.SeedFeatureParts.SeedAction;
import org.wolvitor.Classes.startup.SeedFeatureParts.SeedPassive;
import org.wolvitor.Classes.startup.SeedFeatureParts.Uses;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AbilityPurpose;
import org.wolvitor.enums.FeatPrerequisiteType;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.RegainAt;
import org.wolvitor.enums.SelectionType;
import org.wolvitor.enums.SpellChoiceAccess;

import java.util.List;

// The whole content of musicsync-server/src/main/resources/seed/srd-feats.json,
// written by curation/feats/build-seed.mjs and applied by SrdFeatSeedApplier
// (umbrella seeding spec, E4). `version` goes up by one on every content
// change; SeedState ("srd-feats") records the last version applied.
//
// A feat's parts follow the feats spec's shape (D4-D8): top-level parts are
// GRANTED or a Selection (CHOICE); an OPTIONS Selection's options may hold
// nested Selections (D6), whose options hold none. Parts have no level (D5):
// the seeder stores 1. Every Selection has exactly one pick-count row (D8),
// carried here as `picks`.
public record SeedFeatFile(int version, String generatedAt, String source, List<Entry> entries) {

    // `srd` is false for the 41 authored non-SRD feats (seeding spec D8).
    public record Entry(String sourceKey, String name, boolean srd, boolean repeatable, String description,
                        List<Prerequisite> prerequisites, List<Part> parts, String curationNote) {
    }

    // Feats D9. `proficiencyValue` is an ArmorProficiency / WeaponProficiency
    // / ToolProficiency constant name; `requiredFeat` a feat source key.
    public record Prerequisite(FeatPrerequisiteType type, Integer value, List<Ability> abilities,
                               ProficiencyCategory proficiencyCategory, String proficiencyValue,
                               String requiredFeat, String text) {
    }

    public record Part(String sourceKey, String name, FeatureKind kind, String description, Uses uses,
                       Selection selection, List<Option> options, List<SeedAction> actions,
                       List<SeedPassive> passives, String curationNote) {
    }

    // `spellClass` is a global class source key ("wizard"), or null (D7).
    // `secondProficiencyCategory` makes a proficiency pick skill-or-tool
    // (Skilled); `grantsSavingThrow` makes an ability pick also grant that
    // saving throw (Resilient) -- both B2b. The last five are the SPELLS
    // choice settings (B3a), as in SeedClassFeatureFile.Selection.
    public record Selection(SelectionType type, ProficiencyCategory proficiencyCategory, List<Ability> abilities,
                            AbilityPurpose abilityPurpose, boolean allowRepeat, Integer spellLevel,
                            String spellClass, int picks, ProficiencyCategory secondProficiencyCategory,
                            boolean grantsSavingThrow, boolean ritualOnly, boolean attackRollOnly,
                            SpellChoiceAccess spellAccess, Integer spellUses, RegainAt spellRegainAt) {
    }

    // An OPTION; `selections` are its nested Selections (CHOICE parts).
    public record Option(String sourceKey, String name, String description, Uses uses, List<SeedAction> actions,
                         List<SeedPassive> passives, List<Part> selections) {
    }
}
