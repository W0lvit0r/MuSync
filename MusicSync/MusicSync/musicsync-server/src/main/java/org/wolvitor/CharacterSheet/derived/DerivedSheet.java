package org.wolvitor.CharacterSheet.derived;

import org.wolvitor.CharacterSheet.entities.CharacterSkill;
import org.wolvitor.CharacterSheet.utils.CharacterMath;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.ProficencyLevel;

import java.util.Map;

// The character's derived values, computed at read time by SheetCalculator.
public record DerivedSheet(
        Map<Ability, Derived> abilityScores,          // missing key = stored score null
        Derived proficiencyBonus,
        Map<Ability, Derived> savingThrows,           // missing key = score null
        Map<Ability, Boolean> savingThrowProficient,  // all six keys
        Map<CharacterSkill, Derived> skills,          // IdentityHashMap; missing = governing score null
        Map<CharacterSkill, ProficencyLevel> skillProficiency, // IdentityHashMap, all skills
        Derived initiative,                           // null iff DEX null
        Derived armorClass) {                         // null iff DEX null

    // Modifier of the resolved score; null if the score is missing.
    public Integer abilityModifier(Ability ability) {
        Derived score = abilityScores.get(ability);
        return score == null ? null : CharacterMath.abilityModifier(score.value());
    }
}
