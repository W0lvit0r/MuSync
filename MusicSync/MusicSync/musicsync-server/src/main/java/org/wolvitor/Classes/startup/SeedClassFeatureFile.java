package org.wolvitor.Classes.startup;

import org.wolvitor.Classes.startup.SeedFeatureParts.SeedAction;
import org.wolvitor.Classes.startup.SeedFeatureParts.SeedPassive;
import org.wolvitor.Classes.startup.SeedFeatureParts.Uses;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AbilityPurpose;
import org.wolvitor.enums.ClassScope;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.RegainAt;
import org.wolvitor.enums.SelectionType;
import org.wolvitor.enums.SpellChoiceAccess;

import java.util.List;

// The whole content of musicsync-server/src/main/resources/seed/srd-class-features.json,
// written by curation/classes/build-seed.mjs and applied by
// SrdClassFeatureSeedApplier (umbrella seeding spec, E6). `version` goes up by
// one on every content change; SeedState ("srd-class-features") records the
// last version applied.
//
// Only the features of the 13 global classes: hit dice, abilities, caster
// progression, spell budgets and the Subclass Selection feature belong to
// other seeders (D14). Feature levels are class levels.
public record SeedClassFeatureFile(int version, String generatedAt, String source, List<Entry> entries) {

    // `classKey` is a global class source key.
    public record Entry(String classKey, boolean srd, List<SeedFeature> features) {
    }

    // A class feature, or a nested Selection inside an option (feats D6
    // shape: feature -> OPTIONS -> option -> Selection; the build keeps it at
    // that depth). A nested Selection carries its parent's level and one
    // pick-count row.
    public record SeedFeature(String sourceKey, String name, int level, FeatureKind kind, String description,
                              Uses uses, Selection selection, List<SeedOption> options, List<SeedAction> actions,
                              List<SeedPassive> passives, String curationNote) {
    }

    // `spellClass` is a global class source key, or null. The last five are
    // the PROFICIENCY choice properties (character creation B2):
    // `allowedValues` holds enum constant names of the category,
    // `allowedSkills` skill names; both empty = any. `proficiencyLevel` null
    // = FULL, `classScope` null = ANY. The five after them are the SPELLS
    // choice settings (character creation B3a): the pick is limited to
    // rituals / attack-roll spells, and how the picked spells are available
    // (`spellAccess` null = ALWAYS; uses and rest type only with LIMITED).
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
                             List<SeedAction> actions, List<SeedPassive> passives, List<SeedFeature> selections) {
    }
}
