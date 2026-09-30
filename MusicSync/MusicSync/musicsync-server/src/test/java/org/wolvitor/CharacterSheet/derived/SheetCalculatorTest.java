package org.wolvitor.CharacterSheet.derived;

import org.junit.jupiter.api.Test;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterSkill;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Modifications.entities.CharacterValueModification;
import org.wolvitor.Modifications.entities.Modification;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AdjustableValue;
import org.wolvitor.enums.ModificationOrigin;
import org.wolvitor.enums.ModificationType;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.ValueSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.abilityModifier;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.character;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.characterClass;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.classFeature;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.entry;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.feat;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.feature;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.flat;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.grants;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.labelled;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.manualValueMod;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.onSave;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.onSkill;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.onValue;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.passive;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.skill;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.skillDefinition;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.skillGrant;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.sourced;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.species;

class SheetCalculatorTest {

    private final SheetCalculator calculator = new SheetCalculator();

    private static Character tens() {
        return character(10, 10, 10, 10, 10, 10);
    }

    // ---- proficiency bonus -----------------------------------------------

    @Test
    void proficiencyBonusFollowsTotalLevel() {
        int[] levels = {0, 1, 4, 5, 9, 13, 17, 20};
        int[] expected = {2, 2, 2, 3, 4, 5, 6, 6};
        for (int i = 0; i < levels.length; i++) {
            Character c = tens();
            entry(c, characterClass("Fighter"), levels[i], true);
            assertEquals(expected[i], calculator.derive(c).proficiencyBonus().value(), "level " + levels[i]);
        }
    }

    @Test
    void multiclassLevelsAddUpForProficiency() {
        Character c = tens();
        entry(c, characterClass("Cleric"), 3, true);
        entry(c, characterClass("Wizard"), 2, false);
        assertEquals(3, calculator.derive(c).proficiencyBonus().value());
    }

    @Test
    void manualProficiencyBonusModificationApplies() {
        Character c = tens();
        entry(c, characterClass("Fighter"), 1, true);
        CharacterValueModification manual = manualValueMod(c, AdjustableValue.PROFICIENCY_BONUS, ModificationType.BONUS, 1);

        Derived pb = calculator.derive(c).proficiencyBonus();

        assertEquals(3, pb.value());
        assertEquals(1, pb.modifications().size());
        assertSame(manual, pb.modifications().get(0));
    }

    @Test
    void proficiencyBonusPassiveMayNotUseProficiencyBonusAsItsValue() {
        Character c = tens();
        CharacterClass cls = characterClass("Odd");
        classFeature(cls, "Loop", 1, passive("Loop",
                onValue(AdjustableValue.PROFICIENCY_BONUS, sourced(ModificationType.BONUS, ValueSource.PROFICIENCY_BONUS))));
        entry(c, cls, 1, true);

        Derived pb = calculator.derive(c).proficiencyBonus();

        assertEquals(2, pb.value());
        assertTrue(pb.modifications().isEmpty());
    }

    // ---- ability scores --------------------------------------------------

    @Test
    void abilityScoreResolvesManualAndPassiveMods() {
        Character c = character(14, 10, 10, 10, 10, 10);
        CharacterClass cls = characterClass("Fighter");
        Feature asi = classFeature(cls, "Ability Score Improvement", 1, passive("ASI",
                labelled("ASI +2", onValue(AdjustableValue.STRENGTH, flat(ModificationType.BONUS, 2)))));
        entry(c, cls, 1, true);

        DerivedSheet sheet = calculator.derive(c);
        Derived str = sheet.abilityScores().get(Ability.STR);

        assertEquals(16, str.value());
        assertEquals(3, sheet.abilityModifier(Ability.STR));
        assertEquals(1, str.modifications().size());
        Modification mod = str.modifications().get(0);
        assertEquals(ModificationOrigin.PASSIVE, mod.getOrigin());
        assertEquals("ASI +2", mod.getLabel());
        assertEquals(2, mod.getValue());
        assertSame(asi, mod.getSourceFeature());
    }

    @Test
    void missingScoreIsAMissingKey() {
        Character c = character(10, 10, 10, 10, null, 10);
        DerivedSheet sheet = calculator.derive(c);
        assertFalse(sheet.abilityScores().containsKey(Ability.WIS));
        assertNull(sheet.abilityModifier(Ability.WIS));
        assertFalse(sheet.savingThrows().containsKey(Ability.WIS));
        assertEquals(6, sheet.savingThrowProficient().size());
    }

    // ---- saving throws ---------------------------------------------------

    @Test
    void savingThrowUsesResolvedScoreAndFirstClassSaves() {
        Character c = character(12, 10, 10, 10, 16, 10);
        entry(c, characterClass("Cleric", Ability.WIS, Ability.CHA), 5, true);

        DerivedSheet sheet = calculator.derive(c);

        assertEquals(6, sheet.savingThrows().get(Ability.WIS).value());
        assertTrue(sheet.savingThrowProficient().get(Ability.WIS));
        assertEquals(1, sheet.savingThrows().get(Ability.STR).value());
        assertFalse(sheet.savingThrowProficient().get(Ability.STR));
    }

    @Test
    void secondClassGrantsNoSaves() {
        Character c = tens();
        entry(c, characterClass("Fighter", Ability.STR, Ability.CON), 1, true);
        entry(c, characterClass("Cleric", Ability.WIS, Ability.CHA), 1, false);

        DerivedSheet sheet = calculator.derive(c);

        assertFalse(sheet.savingThrowProficient().get(Ability.WIS));
        assertTrue(sheet.savingThrowProficient().get(Ability.STR));
    }

    @Test
    void storedSaveFlagStillCounts() {
        Character c = tens();
        c.setSavingThrowWisdomProficient(true);
        entry(c, characterClass("Fighter", Ability.STR, Ability.CON), 1, true);

        DerivedSheet sheet = calculator.derive(c);

        assertTrue(sheet.savingThrowProficient().get(Ability.WIS));
        assertEquals(2, sheet.savingThrows().get(Ability.WIS).value());
    }

    @Test
    void diamondSoulStyleBonusAddsProficiency() {
        Character c = character(10, 10, 14, 10, 10, 10);
        CharacterClass monk = characterClass("Monk", Ability.STR, Ability.DEX);
        classFeature(monk, "Diamond Soul", 1, passive("Diamond Soul",
                onSave(Ability.CON, sourced(ModificationType.BONUS, ValueSource.PROFICIENCY_BONUS))));
        entry(c, monk, 1, true);

        Derived con = calculator.derive(c).savingThrows().get(Ability.CON);

        assertEquals(2 + 2, con.value());
        assertEquals(1, con.modifications().size());
    }

    // ---- skills ----------------------------------------------------------

    @Test
    void skillUsesHighestOfStoredAndGrantedProficiency() {
        Character c = character(10, 10, 10, 10, 14, 10);
        SkillDefinition perceptionDef = skillDefinition("Perception", Ability.WIS);
        CharacterSkill perception = skill(c, perceptionDef, ProficencyLevel.FULL);
        entry(c, characterClass("Fighter"), 1, true);
        species(c, "Sharp-eyed", feature("Keen Senses", 1,
                grants("Keen Senses", skillGrant(perceptionDef, ProficencyLevel.EXPERTISE))));

        DerivedSheet sheet = calculator.derive(c);

        assertEquals(2 + 2 * 2, sheet.skills().get(perception).value());
        assertEquals(ProficencyLevel.EXPERTISE, sheet.skillProficiency().get(perception));
    }

    @Test
    void storedProficiencyWinsWhenHigherThanTheGrant() {
        Character c = tens();
        SkillDefinition def = skillDefinition("Perception", Ability.WIS);
        CharacterSkill perception = skill(c, def, ProficencyLevel.EXPERTISE);
        species(c, "Elf", feature("Keen Senses", 1, grants("Keen Senses", skillGrant(def, ProficencyLevel.FULL))));

        assertEquals(ProficencyLevel.EXPERTISE, calculator.derive(c).skillProficiency().get(perception));
    }

    @Test
    void skillPassiveModAppliesOnlyToItsSkill() {
        Character c = character(10, 14, 10, 10, 10, 10);
        SkillDefinition stealthDef = skillDefinition("Stealth", Ability.DEX);
        CharacterSkill stealth = skill(c, stealthDef, ProficencyLevel.NONE);
        CharacterSkill perception = skill(c, skillDefinition("Perception", Ability.WIS), ProficencyLevel.NONE);
        feat(c, "Sneaky", feature("Sneaky", 1, passive("Sneaky",
                onSkill(stealthDef, flat(ModificationType.BONUS, 1)))));

        DerivedSheet sheet = calculator.derive(c);

        assertEquals(3, sheet.skills().get(stealth).value());
        assertEquals(1, sheet.skills().get(stealth).modifications().size());
        assertEquals(0, sheet.skills().get(perception).value());
        assertTrue(sheet.skills().get(perception).modifications().isEmpty());
    }

    @Test
    void skillPassiveMatchesBySkillDefinitionIdWhenBothArePersisted() {
        Character c = tens();
        SkillDefinition onSheet = skillDefinition("Stealth", Ability.DEX);
        onSheet.setId(7L);
        SkillDefinition inCatalogue = skillDefinition("Stealth", Ability.DEX);
        inCatalogue.setId(7L);
        CharacterSkill stealth = skill(c, onSheet, ProficencyLevel.NONE);
        feat(c, "Sneaky", feature("Sneaky", 1, passive("Sneaky",
                onSkill(inCatalogue, flat(ModificationType.BONUS, 1)))));

        assertEquals(1, calculator.derive(c).skills().get(stealth).value());
    }

    @Test
    void skillWithMissingGoverningScoreIsAMissingKeyButKeepsItsProficiency() {
        Character c = character(10, 10, 10, 10, null, 10);
        CharacterSkill perception = skill(c, skillDefinition("Perception", Ability.WIS), ProficencyLevel.FULL);

        DerivedSheet sheet = calculator.derive(c);

        assertFalse(sheet.skills().containsKey(perception));
        assertEquals(ProficencyLevel.FULL, sheet.skillProficiency().get(perception));
    }

    // ---- initiative / armor class ----------------------------------------

    @Test
    void initiativeIsDexModPlusPassives() {
        Character c = character(10, 14, 10, 10, 10, 10);
        feat(c, "Alert", feature("Alert", 1, passive("Alert",
                onValue(AdjustableValue.INITIATIVE, flat(ModificationType.BONUS, 5)))));

        assertEquals(7, calculator.derive(c).initiative().value());
    }

    @Test
    void unarmoredArmorClassIs10PlusDex() {
        Character c = character(10, 14, 10, 10, 10, 10);
        assertEquals(12, calculator.derive(c).armorClass().value());
    }

    private static CharacterClass barbarianWithUnarmoredDefense() {
        CharacterClass barbarian = characterClass("Barbarian", Ability.STR, Ability.CON);
        classFeature(barbarian, "Unarmored Defense", 1, passive("Unarmored Defense",
                onValue(AdjustableValue.ARMOR_CLASS, flat(ModificationType.SET_BASE, 10)),
                onValue(AdjustableValue.ARMOR_CLASS, abilityModifier(ModificationType.BONUS, Ability.DEX)),
                onValue(AdjustableValue.ARMOR_CLASS, abilityModifier(ModificationType.BONUS, Ability.CON))));
        return barbarian;
    }

    @Test
    void unarmoredDefenseReplacesTheBase() {
        Character c = character(10, 14, 16, 10, 10, 10);
        entry(c, barbarianWithUnarmoredDefense(), 1, true);

        Derived ac = calculator.derive(c).armorClass();

        assertEquals(10 + 2 + 3, ac.value());
        assertEquals(3, ac.modifications().size());
    }

    @Test
    void abilityModifierSourceUsesTheStoredScore() {
        Character c = character(10, 14, 16, 10, 10, 10);
        CharacterClass barbarian = barbarianWithUnarmoredDefense();
        classFeature(barbarian, "Nimble", 1, passive("Nimble",
                onValue(AdjustableValue.DEXTERITY, flat(ModificationType.BONUS, 2))));
        entry(c, barbarian, 1, true);

        DerivedSheet sheet = calculator.derive(c);

        assertEquals(16, sheet.abilityScores().get(Ability.DEX).value());
        Modification dexTerm = sheet.armorClass().modifications().stream()
                .filter(m -> m.getLabel().contains("DEX")).findFirst().orElseThrow();
        assertEquals(2, dexTerm.getValue());
        assertEquals(10 + 2 + 3, sheet.armorClass().value());
        // Initiative itself reads the resolved score.
        assertEquals(3, sheet.initiative().value());
    }

    @Test
    void levelSourceUsesTheFeaturesLevelBasis() {
        Character c = tens();
        entry(c, characterClass("Fighter"), 3, true);
        CharacterClass rogue = characterClass("Rogue");
        classFeature(rogue, "Quick", 1, passive("Quick",
                onValue(AdjustableValue.INITIATIVE, sourced(ModificationType.BONUS, ValueSource.LEVEL))));
        entry(c, rogue, 4, false);

        assertEquals(4, calculator.derive(c).initiative().value());
    }

    @Test
    void featuresAboveTheEntryLevelDoNotApply() {
        Character c = tens();
        CharacterClass cls = characterClass("Rogue");
        classFeature(cls, "Late", 5, passive("Late",
                onValue(AdjustableValue.INITIATIVE, flat(ModificationType.BONUS, 5))));
        entry(c, cls, 3, true);

        Derived initiative = calculator.derive(c).initiative();

        assertEquals(0, initiative.value());
        assertTrue(initiative.modifications().isEmpty());
    }

    @Test
    void nullDexterityMeansNullInitiativeAndAc() {
        Character c = character(10, null, 10, 10, 10, 10);
        DerivedSheet sheet = calculator.derive(c);
        assertNull(sheet.initiative());
        assertNull(sheet.armorClass());
    }

    @Test
    void storedManualRowsAreKeptAlongsidePassives() {
        Character c = character(10, 14, 10, 10, 10, 10);
        CharacterValueModification manual = manualValueMod(c, AdjustableValue.ARMOR_CLASS, ModificationType.BONUS, 1);
        feat(c, "Defensive", feature("Defensive", 1, passive("Defensive",
                onValue(AdjustableValue.ARMOR_CLASS, flat(ModificationType.BONUS, 1)))));

        Derived ac = calculator.derive(c).armorClass();

        assertEquals(14, ac.value());
        List<Modification> mods = ac.modifications();
        assertSame(manual, mods.get(0));
        assertEquals(ModificationOrigin.PASSIVE, mods.get(1).getOrigin());
    }
}
