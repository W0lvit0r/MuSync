package org.wolvitor.CharacterSheet.derived;

import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterSkill;
import org.wolvitor.CharacterSheet.entities.SenseEntry;
import org.wolvitor.CharacterSheet.entities.SpeedEntry;
import org.wolvitor.CharacterSheet.utils.CharacterMath;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.SenseType;
import org.wolvitor.enums.SpeedType;

import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.Map;

// What the sheet showed before derivation -- the targets D4 preserves.
// Null / missing key = nothing to preserve for that value.
public record ImportedValues(Map<Ability, Integer> abilityScores,
                             Integer proficiencyBonus, Map<Ability, Integer> savingThrows,
                             Map<CharacterSkill, Integer> skills, Integer initiative, Integer armorClass,
                             Integer maxHp, Integer passivePerception, Integer passiveInsight,
                             Integer passiveInvestigation, Map<SpeedType, Integer> speeds,
                             Map<SenseType, Integer> senses) {

    // Recomputes the pre-epic display values from the stored columns (the
    // formulas of the removed SavingThrowCalculator/SkillCalculator, minus
    // modifications -- no producer of stored rows existed before this epic):
    // save = savingThrow<A> + (flag && PB != null ? PB : 0); skill = mod(stored
    // governing score) + proficiencyScaledBonus(stored proficiency, stored PB);
    // speeds/senses = each stored entry's baseValue (the first entry per type,
    // which is the one SheetCalculator takes as the base). abilityScores = the
    // six stored scores, the non-null ones.
    public static ImportedValues fromStoredColumns(Character character) {
        Integer pb = character.getProficiencyBonus();

        // B2a D10: an imported character's stored scores are the PDF's final numbers.
        Map<Ability, Integer> scores = new EnumMap<>(Ability.class);
        for (Ability a : Ability.values()) {
            Integer score = storedScore(character, a);
            if (score != null) scores.put(a, score);
        }

        Map<Ability, Integer> saves = new EnumMap<>(Ability.class);
        for (Ability a : Ability.values()) {
            Integer raw = storedSave(character, a);
            if (raw != null) saves.put(a, raw + (storedSaveFlag(character, a) && pb != null ? pb : 0));
        }

        Map<CharacterSkill, Integer> skills = new IdentityHashMap<>();
        if (character.getSkills() != null) {
            for (CharacterSkill skill : character.getSkills()) {
                Integer score = skill.getGoverningAbility() == null ? null
                        : storedScore(character, skill.getGoverningAbility());
                if (score == null) continue;
                ProficencyLevel level = skill.getProficiency() == null ? ProficencyLevel.NONE : skill.getProficiency();
                skills.put(skill, CharacterMath.abilityModifier(score)
                        + (pb == null ? 0 : CharacterMath.proficiencyScaledBonus(level, pb)));
            }
        }

        Map<SpeedType, Integer> speeds = new EnumMap<>(SpeedType.class);
        if (character.getSpeeds() != null) {
            for (SpeedEntry e : character.getSpeeds()) {
                if (e.getType() != null && e.getBaseValue() != null) speeds.putIfAbsent(e.getType(), e.getBaseValue());
            }
        }
        Map<SenseType, Integer> senses = new EnumMap<>(SenseType.class);
        if (character.getSenses() != null) {
            for (SenseEntry e : character.getSenses()) {
                if (e.getType() != null && e.getBaseValue() != null) senses.putIfAbsent(e.getType(), e.getBaseValue());
            }
        }

        return new ImportedValues(scores, pb, saves, skills, character.getInitiative(), character.getArmorClass(),
                character.getMaxHp(), character.getPassivePerception(), character.getPassiveInsight(),
                character.getPassiveInvestigation(), speeds, senses);
    }

    private static Integer storedSave(Character c, Ability a) {
        return switch (a) {
            case STR -> c.getSavingThrowStrength();
            case DEX -> c.getSavingThrowDexterity();
            case CON -> c.getSavingThrowConstitution();
            case INT -> c.getSavingThrowIntelligence();
            case WIS -> c.getSavingThrowWisdom();
            case CHA -> c.getSavingThrowCharisma();
        };
    }

    private static boolean storedSaveFlag(Character c, Ability a) {
        return switch (a) {
            case STR -> c.isSavingThrowStrengthProficient();
            case DEX -> c.isSavingThrowDexterityProficient();
            case CON -> c.isSavingThrowConstitutionProficient();
            case INT -> c.isSavingThrowIntelligenceProficient();
            case WIS -> c.isSavingThrowWisdomProficient();
            case CHA -> c.isSavingThrowCharismaProficient();
        };
    }

    private static Integer storedScore(Character c, Ability a) {
        return switch (a) {
            case STR -> c.getStrength();
            case DEX -> c.getDexterity();
            case CON -> c.getConstitution();
            case INT -> c.getIntelligence();
            case WIS -> c.getWisdom();
            case CHA -> c.getCharisma();
        };
    }
}
