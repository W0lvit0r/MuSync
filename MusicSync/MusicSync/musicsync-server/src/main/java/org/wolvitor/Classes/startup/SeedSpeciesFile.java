package org.wolvitor.Classes.startup;

import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AbilityPurpose;
import org.wolvitor.enums.ActionType;
import org.wolvitor.enums.AdjustableValue;
import org.wolvitor.enums.ConditionEffectMode;
import org.wolvitor.enums.Conditions;
import org.wolvitor.enums.CreatureType;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.DamageTypes;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ModificationTargetType;
import org.wolvitor.enums.ModificationType;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.RegainAt;
import org.wolvitor.enums.SelectionType;
import org.wolvitor.enums.SenseType;
import org.wolvitor.enums.SizeEnum;
import org.wolvitor.enums.SpeedType;
import org.wolvitor.enums.SpellAccessType;
import org.wolvitor.enums.TimeUnit;
import org.wolvitor.enums.UsesSource;
import org.wolvitor.enums.ValueSource;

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

    public record Uses(UsesSource source, Integer flat, Ability ability, Integer perLevelMultiplier,
                       List<UseRow> rows, RegainAt regainAt) {
    }

    public record UseRow(int level, Integer maxUses) {
    }

    public record Selection(SelectionType type, ProficiencyCategory proficiencyCategory, List<Ability> abilities,
                            AbilityPurpose abilityPurpose, boolean allowRepeat, Integer spellLevel,
                            List<PickCount> pickCounts) {
    }

    public record PickCount(int level, int picks) {
    }

    // An OPTION of an OPTIONS choice; it takes its choice's level.
    public record SeedOption(String sourceKey, String name, String description, Uses uses,
                             List<SeedAction> actions, List<SeedPassive> passives) {
    }

    public record SeedAction(String name, String description, ActionType actionType, boolean attack,
                             Ability mainAbility, Integer range, Integer durationAmount, TimeUnit durationUnit,
                             int useCost, List<SeedActionDamage> damages) {
    }

    // `scalingRows[].level` is total character level for species (spec D6/D7).
    public record SeedActionDamage(DamageDie die, int amount, Integer baseDamage, DamageTypes damageType,
                                   ValueSource valueSource, Ability abilityRef, int castQuantity,
                                   List<ScalingRow> scalingRows) {
    }

    public record ScalingRow(int level, Integer amount, DamageDie die, Integer flatDamage) {
    }

    public record SeedPassive(String name, String description, List<SeedModification> modifications,
                              List<SeedCondition> conditions, List<SeedSpellGrant> spells) {
    }

    // `skill` is a SkillDefinition name ("Perception"), resolved at seed time.
    public record SeedModification(ModificationTargetType targetType, AdjustableValue adjustableValue, String skill,
                                   Ability savingThrowAbility, SpeedType speedType, SenseType senseType,
                                   ModificationType type, ValueSource valueSource, Integer flatValue,
                                   Ability sourceAbility, String label) {
    }

    public record SeedCondition(Conditions condition, ConditionEffectMode mode) {
    }

    // Resolved against the global spells by name, case-insensitively (spec D15).
    public record SeedSpellGrant(String spellName, SpellAccessType accessType, Integer maxUses, RegainAt regainAt) {
    }
}
