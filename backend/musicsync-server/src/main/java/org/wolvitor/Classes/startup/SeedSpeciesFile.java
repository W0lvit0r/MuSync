package org.wolvitor.Classes.startup;

import org.wolvitor.Classes.startup.SeedFeatureParts.SeedAction;
import org.wolvitor.Classes.startup.SeedFeatureParts.SeedPassive;
import org.wolvitor.Classes.startup.SeedFeatureParts.Uses;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AbilityPurpose;
import org.wolvitor.enums.ClassScope;
import org.wolvitor.enums.CreatureType;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.RegainAt;
import org.wolvitor.enums.SelectionType;
import org.wolvitor.enums.SizeEnum;
import org.wolvitor.enums.SpellChoiceAccess;

import java.util.List;

// The whole content of musicsync-server/src/main/resources/seed/srd-species.json,
// written by curation/species/build-seed.mjs and applied by SrdSpeciesSeedApplier
// (umbrella seeding spec, E3). `version` goes up by one on every content
// change; SeedState ("srd-species") records the last version applied.
//
// The nested records mirror the feature-tree entities one for one (Species,
// Feature, FeatureUseRow, FeaturePickCount, Action, Damage, DamageScalingRow,
// Passive, ModificationEffect, ConditionEffect, SpellEffect), minus DB-only
// columns. Entries come parents first, so a leaf's parentSourceKey always
// refers to an entry above it.
// Shared tree-part records (uses, actions, passives) live in SeedFeatureParts.
public record SeedSpeciesFile(int version, String generatedAt, String source, List<Entry> entries) {

    // A parent (has subspecies, owns no features) or a leaf. `srd` is false
    // for the authored non-SRD leaves (seeding spec D8).
    public record Entry(String sourceKey, String name, String parentSourceKey, boolean srd, String description,
                        CreatureType creatureType, List<SizeEnum> sizes, List<Ability> spellcastingAbilities,
                        List<SeedFeature> features) {
    }

    // `level` is total character level (species spec D8).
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

    // An OPTION of an OPTIONS choice; it takes its choice's level.
    public record SeedOption(String sourceKey, String name, String description, Uses uses,
                             List<SeedAction> actions, List<SeedPassive> passives) {
    }

}
