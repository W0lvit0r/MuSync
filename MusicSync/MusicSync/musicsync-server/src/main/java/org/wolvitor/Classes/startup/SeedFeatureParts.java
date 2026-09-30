package org.wolvitor.Classes.startup;

import org.wolvitor.enums.Ability;
import org.wolvitor.enums.ActionType;
import org.wolvitor.enums.AdjustableValue;
import org.wolvitor.enums.ConditionEffectMode;
import org.wolvitor.enums.Conditions;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.DamageTypes;
import org.wolvitor.enums.ModificationTargetType;
import org.wolvitor.enums.ModificationType;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.RegainAt;
import org.wolvitor.enums.SenseType;
import org.wolvitor.enums.SpeedType;
import org.wolvitor.enums.SpellAccessType;
import org.wolvitor.enums.TimeUnit;
import org.wolvitor.enums.UsesSource;
import org.wolvitor.enums.ValueSource;

import java.util.List;

// Feature-tree parts shared by every content seed file (srd-species.json,
// srd-feats.json, and the E5/E6 files to come): a feature's or option's uses,
// actions and passives, mirroring FeatureUseRow, Action, Damage,
// DamageScalingRow, Passive, ModificationEffect, ConditionEffect and
// SpellEffect minus DB-only columns. Written by SeedFeatureWriter.
public final class SeedFeatureParts {

    private SeedFeatureParts() {
    }

    public record Uses(UsesSource source, Integer flat, Ability ability, Integer perLevelMultiplier,
                       List<UseRow> rows, RegainAt regainAt) {
    }

    public record UseRow(int level, Integer maxUses) {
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
                              List<SeedCondition> conditions, List<SeedSpellGrant> spells,
                              List<SeedProficiency> proficiencies) {
    }

    // Derived-sheet-values D10. `skill` is a SkillDefinition name, resolved at seed time.
    public record SeedProficiency(ProficiencyCategory category, String value, String skill,
                                  ProficencyLevel level, boolean firstClassOnly) {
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
