package org.wolvitor.CharacterSheet.derived;

import org.wolvitor.CharacterSheet.entities.CharacterSkill;
import org.wolvitor.CharacterSheet.utils.CharacterMath;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.ArmorProficiency;
import org.wolvitor.enums.Language;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.SenseType;
import org.wolvitor.enums.SizeEnum;
import org.wolvitor.enums.SpeedType;
import org.wolvitor.enums.ToolProficiency;
import org.wolvitor.enums.WeaponProficiency;

import java.util.List;
import java.util.Map;
import java.util.Set;

// The character's derived values, computed at read time by SheetCalculator.
public record DerivedSheet(
        Map<Ability, Derived> abilityScores,          // missing key = stored score null
        Derived proficiencyBonus,
        Map<Ability, Derived> savingThrows,           // missing key = score null
        Map<Ability, Boolean> savingThrowProficient,  // all six keys
        Map<CharacterSkill, Derived> skills,          // IdentityHashMap; missing = governing score null
        Map<CharacterSkill, ProficencyLevel> skillProficiency, // IdentityHashMap, all skills
        Derived initiative,                           // null iff DEX null
        Derived armorClass,                           // null iff DEX null
        Derived maxHp,                                // null iff CON null
        // each null iff the character has no skill row for it AND the fallback ability score is null
        Derived passivePerception, Derived passiveInsight, Derived passiveInvestigation,
        List<DerivedEntry<SpeedType>> speeds,         // SpeedType enum order
        List<DerivedEntry<SenseType>> senses,         // SenseType enum order
        SizeEnum size,                                // stored, else the species' only size, else null
        Integer carryingCapacity, Integer pushDragLift, // null iff STR null
        Set<ArmorProficiency> armorProficiencies, Set<WeaponProficiency> weaponProficiencies,
        Set<ToolProficiency> toolProficiencies, Set<Language> languages) { // EnumSets

    // Modifier of the resolved score; null if the score is missing.
    public Integer abilityModifier(Ability ability) {
        Derived score = abilityScores.get(ability);
        return score == null ? null : CharacterMath.abilityModifier(score.value());
    }
}
