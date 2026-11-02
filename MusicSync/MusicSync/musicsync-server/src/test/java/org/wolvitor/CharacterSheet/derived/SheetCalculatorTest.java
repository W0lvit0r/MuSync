package org.wolvitor.CharacterSheet.derived;

import org.junit.jupiter.api.Test;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterBackgroundReplacement;
import org.wolvitor.CharacterSheet.entities.CharacterFeat;
import org.wolvitor.CharacterSheet.entities.CharacterPick;
import org.wolvitor.CharacterSheet.entities.CharacterSkill;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.Classes.entities.Background;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.Passive;
import org.wolvitor.Modifications.entities.CharacterValueModification;
import org.wolvitor.CharacterSheet.entities.SenseEntry;
import org.wolvitor.CharacterSheet.entities.SpeedEntry;
import org.wolvitor.Modifications.entities.Modification;
import org.wolvitor.Modifications.entities.SenseModification;
import org.wolvitor.Modifications.entities.SpeedModification;
import org.wolvitor.enums.WeaponProficiency;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AdjustableValue;
import org.wolvitor.enums.ModificationOrigin;
import org.wolvitor.enums.ModificationType;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.ArmorProficiency;
import org.wolvitor.enums.Die;
import org.wolvitor.enums.Language;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.SelectionType;
import org.wolvitor.enums.SenseType;
import org.wolvitor.enums.SizeEnum;
import org.wolvitor.enums.SpeedType;
import org.wolvitor.enums.ToolProficiency;
import org.wolvitor.enums.ValueSource;

import java.util.EnumSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.abilityModifier;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.character;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.characterClass;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.choice;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.classFeature;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.entry;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.feat;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.feature;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.flat;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.grants;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.labelled;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.manualValueMod;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.manualSaveMod;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.manualSkillMod;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.nest;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.scoreChoice;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.grant;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.onSense;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.onSpeed;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.senseEntry;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.speedEntry;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.onSave;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.onSkill;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.onValue;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.option;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.passive;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.pickCount;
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
        Character c = character(12, 10, 10, 10, 10, 10);
        manualValueMod(c, AdjustableValue.STRENGTH, ModificationType.BONUS, 2);
        CharacterClass cls = characterClass("Fighter");
        Feature asi = classFeature(cls, "Ability Score Improvement", 1, passive("ASI",
                labelled("ASI +2", onValue(AdjustableValue.STRENGTH, flat(ModificationType.BONUS, 2)))));
        entry(c, cls, 1, true);

        DerivedSheet sheet = calculator.derive(c);
        Derived str = sheet.abilityScores().get(Ability.STR);

        assertEquals(16, str.value());
        assertEquals(3, sheet.abilityModifier(Ability.STR));
        assertEquals(2, str.modifications().size());
        assertEquals(ModificationOrigin.MANUAL, str.modifications().get(0).getOrigin());
        Modification mod = str.modifications().get(1);
        assertEquals(ModificationOrigin.PASSIVE, mod.getOrigin());
        assertEquals("Fighter: ASI +2", mod.getLabel());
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
        entry(c, monk, 5, true);

        Derived con = calculator.derive(c).savingThrows().get(Ability.CON);

        // level 5: PB 3, distinct from the CON modifier (2)
        assertEquals(2 + 3, con.value());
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
    void abilityModifierSourceUsesTheDerivedScore() {
        Character c = character(10, 14, 16, 10, 10, 10);
        CharacterClass barbarian = barbarianWithUnarmoredDefense();
        classFeature(barbarian, "Nimble", 1, passive("Nimble",
                onValue(AdjustableValue.DEXTERITY, flat(ModificationType.BONUS, 2))));
        entry(c, barbarian, 1, true);

        DerivedSheet sheet = calculator.derive(c);

        assertEquals(16, sheet.abilityScores().get(Ability.DEX).value());
        Modification dexTerm = sheet.armorClass().modifications().stream()
                .filter(m -> m.getLabel().contains("DEX")).findFirst().orElseThrow();
        // B2a P1: the effect reads the resolved score, as initiative does.
        assertEquals(3, dexTerm.getValue());
        assertEquals(10 + 3 + 3, sheet.armorClass().value());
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

    // ---- max HP (D7: fixed average) ----------------------------------------

    private static CharacterClass withHitDie(String name, Die die) {
        CharacterClass cls = characterClass(name);
        cls.setHitDie(die);
        return cls;
    }

    @Test
    void maxHpUsesFixedAverage() {
        Character c = character(10, 10, 14, 10, 10, 10);
        entry(c, withHitDie("Fighter", Die.D10), 3, true);
        assertEquals(10 + 2 * 6 + 2 * 3, calculator.derive(c).maxHp().value());
    }

    @Test
    void multiclassHpUsesAverageForLaterClasses() {
        Character c = tens();
        entry(c, withHitDie("Wizard", Die.D6), 1, true);
        entry(c, withHitDie("Fighter", Die.D10), 2, false);
        assertEquals(6 + 2 * 6, calculator.derive(c).maxHp().value());
    }

    @Test
    void unlinkedEntriesContributeOnlyCon() {
        Character c = character(10, 10, 14, 10, 10, 10);
        entry(c, null, 4, true);
        assertEquals(8, calculator.derive(c).maxHp().value());
    }

    @Test
    void toughAddsTwicePerLevel() {
        Character c = tens();
        entry(c, withHitDie("Fighter", Die.D10), 5, true);
        feat(c, "Tough", feature("Tough", 1, passive("Tough",
                onValue(AdjustableValue.MAX_HP, sourced(ModificationType.BONUS, ValueSource.LEVEL)),
                onValue(AdjustableValue.MAX_HP, sourced(ModificationType.BONUS, ValueSource.LEVEL)))));
        assertEquals(10 + 4 * 6 + 10, calculator.derive(c).maxHp().value());
    }

    @Test
    void nullConstitutionMeansNullHp() {
        Character c = character(10, 10, null, 10, 10, 10);
        entry(c, withHitDie("Fighter", Die.D10), 3, true);
        assertNull(calculator.derive(c).maxHp());
    }

    // ---- passive scores ----------------------------------------------------

    @Test
    void passivePerceptionIs10PlusSkill() {
        Character c = character(10, 10, 10, 10, 16, 10);
        skill(c, skillDefinition("Perception", Ability.WIS), ProficencyLevel.FULL);
        assertEquals(15, calculator.derive(c).passivePerception().value());
    }

    @Test
    void passiveWithoutTheSkillRowUsesTheAbility() {
        Character c = character(10, 10, 10, 10, 14, 10);
        assertEquals(12, calculator.derive(c).passiveInsight().value());
    }

    @Test
    void passiveIsNullWithoutSkillRowAndAbility() {
        Character c = character(10, 10, 10, null, 10, 10);
        assertNull(calculator.derive(c).passiveInvestigation());
    }

    @Test
    void observantAddsFive() {
        Character c = tens();
        feat(c, "Observant", feature("Observant", 1, passive("Observant",
                onValue(AdjustableValue.PASSIVE_PERCEPTION, flat(ModificationType.BONUS, 5)))));
        assertEquals(15, calculator.derive(c).passivePerception().value());
    }

    // ---- speeds / senses / size --------------------------------------------

    @Test
    void speciesSpeedApplies() {
        Character c = tens();
        species(c, "Human", feature("Speed", 1, passive("Speed",
                onSpeed(SpeedType.WALKING, flat(ModificationType.SET_BASE, 30)))));
        List<DerivedEntry<SpeedType>> speeds = calculator.derive(c).speeds();
        assertEquals(1, speeds.size());
        assertEquals(SpeedType.WALKING, speeds.get(0).type());
        assertEquals(30, speeds.get(0).derived().value());
    }

    @Test
    void storedSpeedEntryKeepsItsBaseWithoutPassives() {
        Character c = tens();
        speedEntry(c, SpeedType.WALKING, 25);
        assertEquals(25, calculator.derive(c).speeds().get(0).derived().value());
    }

    @Test
    void setBaseBeatsTheStoredBase() {
        Character c = tens();
        speedEntry(c, SpeedType.WALKING, 25);
        species(c, "Human", feature("Speed", 1, passive("Speed",
                onSpeed(SpeedType.WALKING, flat(ModificationType.SET_BASE, 30)))));
        assertEquals(30, calculator.derive(c).speeds().get(0).derived().value());
    }

    @Test
    void sensesMergeStoredAndPassive() {
        Character c = tens();
        senseEntry(c, SenseType.DARKVISION, 60);
        species(c, "Odd", feature("Blind", 1, passive("Blind",
                onSense(SenseType.BLINDSIGHT, flat(ModificationType.SET_BASE, 10)))));
        List<DerivedEntry<SenseType>> senses = calculator.derive(c).senses();
        assertEquals(2, senses.size());
        assertEquals(SenseType.DARKVISION, senses.get(0).type());
        assertEquals(60, senses.get(0).derived().value());
        assertEquals(SenseType.BLINDSIGHT, senses.get(1).type());
        assertEquals(10, senses.get(1).derived().value());
    }

    @Test
    void sizeFallsBackToTheSpeciesOnlySize() {
        Character c = tens();
        species(c, "Gnome").setSizes(EnumSet.of(SizeEnum.SMALL));
        assertEquals(SizeEnum.SMALL, calculator.derive(c).size());
        c.getLinkedSpecies().setSizes(EnumSet.of(SizeEnum.SMALL, SizeEnum.MEDIUM));
        assertNull(calculator.derive(c).size());
        c.setSize(SizeEnum.LARGE);
        assertEquals(SizeEnum.LARGE, calculator.derive(c).size());
    }

    // ---- carrying ----------------------------------------------------------

    @Test
    void carryingCapacityScalesWithSize() {
        int[][] expected = {{150, 300}, {300, 600}, {75, 150}};
        SizeEnum[] sizes = {SizeEnum.MEDIUM, SizeEnum.LARGE, SizeEnum.TINY};
        for (int i = 0; i < sizes.length; i++) {
            Character c = tens();
            c.setSize(sizes[i]);
            DerivedSheet sheet = calculator.derive(c);
            assertEquals(expected[i][0], sheet.carryingCapacity(), sizes[i].name());
            assertEquals(expected[i][1], sheet.pushDragLift(), sizes[i].name());
        }
    }

    @Test
    void nullStrengthMeansNullCarrying() {
        Character c = character(null, 10, 10, 10, 10, 10);
        assertNull(calculator.derive(c).carryingCapacity());
        assertNull(calculator.derive(c).pushDragLift());
    }

    // ---- proficiency sets --------------------------------------------------

    @Test
    void proficienciesAreStoredUnionGranted() {
        Character c = tens();
        c.getArmorProficiencies().add(ArmorProficiency.LIGHT_ARMOR);
        entry(c, characterClass("Fighter"), 1, true);
        species(c, "Dwarf", feature("Armor", 1, grants("Armor",
                grant(ProficiencyCategory.ARMOR, "HEAVY_ARMOR", false))));
        assertEquals(EnumSet.of(ArmorProficiency.LIGHT_ARMOR, ArmorProficiency.HEAVY_ARMOR),
                calculator.derive(c).armorProficiencies());
    }

    @Test
    void firstClassOnlyGrantsNeedTheFirstClass() {
        Character c = tens();
        entry(c, characterClass("Wizard"), 1, true);
        CharacterClass fighter = characterClass("Fighter");
        classFeature(fighter, "Armor", 1, grants("Armor", grant(ProficiencyCategory.ARMOR, "HEAVY_ARMOR", true)));
        entry(c, fighter, 1, false);
        assertFalse(calculator.derive(c).armorProficiencies().contains(ArmorProficiency.HEAVY_ARMOR));
    }

    @Test
    void languageGrantsLandInLanguages() {
        Character c = tens();
        species(c, "Elf", feature("Language", 1, grants("Language",
                grant(ProficiencyCategory.LANGUAGE, "ELVISH", false))));
        assertTrue(calculator.derive(c).languages().contains(Language.ELVISH));
    }

    // ---- cases ported from the four deleted calculators' tests ---------------

    @Test
    void halfProficiencyRoundsDown() {
        Character c = character(10, 10, 10, 10, 10, 10);
        entry(c, characterClass("Fighter"), 17, true); // PB 6
        CharacterSkill stealth = skill(c, skillDefinition("Stealth", Ability.DEX), ProficencyLevel.HALF);
        assertEquals(3, calculator.derive(c).skills().get(stealth).value());
        c.getClasses().get(0).setLevel(9); // PB 4 -> 2
        assertEquals(2, calculator.derive(c).skills().get(stealth).value());
    }

    @Test
    void manualSavingThrowModificationApplies() {
        Character c = tens();
        manualSaveMod(c, Ability.WIS, ModificationType.BONUS, 2);
        DerivedSheet sheet = calculator.derive(c);
        assertEquals(2, sheet.savingThrows().get(Ability.WIS).value());
        assertEquals(0, sheet.savingThrows().get(Ability.STR).value());
    }

    @Test
    void manualSkillModificationApplies() {
        Character c = character(14, 10, 10, 10, 10, 10);
        CharacterSkill athletics = skill(c, skillDefinition("Athletics", Ability.STR), ProficencyLevel.FULL);
        manualSkillMod(athletics, ModificationType.BONUS, 2);
        assertEquals(2 + 2 + 2, calculator.derive(c).skills().get(athletics).value());
    }

    @Test
    void manualBonusOnAStoredSpeedEntryApplies() {
        Character c = tens();
        SpeedEntry walking = SheetFixtures.speedEntry(c, SpeedType.WALKING, 30);
        SpeedModification longstrider = new SpeedModification();
        longstrider.setType(ModificationType.BONUS);
        longstrider.setValue(10);
        walking.getModifications().add(longstrider);
        assertEquals(40, calculator.derive(c).speeds().get(0).derived().value());
    }

    @Test
    void manualOverrideOnAStoredSenseEntryReplacesIt() {
        Character c = tens();
        SenseEntry darkvision = SheetFixtures.senseEntry(c, SenseType.DARKVISION, 60);
        SenseModification devilsSight = new SenseModification();
        devilsSight.setType(ModificationType.OVERRIDE);
        devilsSight.setValue(120);
        darkvision.getModifications().add(devilsSight);
        assertEquals(120, calculator.derive(c).senses().get(0).derived().value());
    }

    // ---- read-path robustness ------------------------------------------------

    @Test
    void anUnknownProficiencyGrantValueIsSkippedAndTheSheetStillDerives() {
        Character c = tens();
        species(c, "Odd", feature("Weapons", 1, grants("Weapons",
                grant(ProficiencyCategory.WEAPON, "NOT_A_WEAPON", false),
                grant(ProficiencyCategory.WEAPON, "LONGSWORD", false))));
        DerivedSheet sheet = calculator.derive(c);
        assertEquals(EnumSet.of(WeaponProficiency.valueOf("LONGSWORD")), sheet.weaponProficiencies());
        assertEquals(2, sheet.proficiencyBonus().value());
    }

    @Test
    void onlyTheSingleFirstClassEntryGetsTheFullFirstLevelDie() {
        Character c = tens();
        entry(c, withHitDie("Fighter", Die.D10), 1, true);
        entry(c, withHitDie("Wizard", Die.D6), 1, true); // a second entry wrongly flagged
        // SheetContext picks the first flagged entry: d10 full + d6 average (4)
        assertEquals(10 + 4, calculator.derive(c).maxHp().value());
    }

    // ---- picks (character creation B8/B9) -----------------------------------

    // A level-1 first class to hang choices on.
    private static CharacterClass firstClass(Character c) {
        CharacterClass cls = characterClass("Bard");
        entry(c, cls, 1, true);
        return cls;
    }

    // A PROFICIENCY choice of the category, allowing `picks` picks from level 1.
    private static Feature proficiencyChoice(CharacterClass cls, long id, ProficiencyCategory category, int picks) {
        Feature selection = pickCount(choice("Choice " + id, id, 1, SelectionType.PROFICIENCY), 1, picks);
        selection.setProficiencyCategory(category);
        cls.getFeatures().add(selection);
        return selection;
    }

    private static SkillDefinition persistedSkill(long id, String name, Ability ability) {
        SkillDefinition def = skillDefinition(name, ability);
        def.setId(id);
        return def;
    }

    @Test
    void fightingStyleDefenseRaisesAc() {
        Character c = character(10, 14, 10, 10, 10, 10);
        CharacterClass fighter = characterClass("Fighter");
        Feature style = pickCount(choice("Fighting Style", 1L, 1, SelectionType.OPTIONS), 1, 1);
        Feature defense = option(style, "Defense", 2L);
        Passive plusOne = passive("Defense", onValue(AdjustableValue.ARMOR_CLASS, flat(ModificationType.BONUS, 1)));
        plusOne.setFeature(defense);
        defense.getPassives().add(plusOne);
        fighter.getFeatures().add(style);
        entry(c, fighter, 1, true);

        assertEquals(12, calculator.derive(c).armorClass().value());

        c.getPicks().add(CharacterPick.option(c, style, defense));
        Derived ac = calculator.derive(c).armorClass();

        assertEquals(13, ac.value());
        assertSame(defense, ac.modifications().get(0).getSourceFeature());
    }

    @Test
    void skillPickGivesProficiency() {
        Character c = character(10, 10, 10, 10, 14, 10);
        SkillDefinition perceptionDef = persistedSkill(7L, "Perception", Ability.WIS);
        CharacterSkill perception = skill(c, perceptionDef, ProficencyLevel.NONE);
        Feature skills = proficiencyChoice(firstClass(c), 1L, ProficiencyCategory.SKILL, 2);
        c.getPicks().add(CharacterPick.skill(c, skills, perceptionDef));

        DerivedSheet sheet = calculator.derive(c);

        assertEquals(2 + 2, sheet.skills().get(perception).value());
        assertEquals(ProficencyLevel.FULL, sheet.skillProficiency().get(perception));
    }

    @Test
    void expertisePickDoublesIt() {
        Character c = character(10, 10, 10, 10, 14, 10);
        SkillDefinition perceptionDef = persistedSkill(7L, "Perception", Ability.WIS);
        CharacterSkill perception = skill(c, perceptionDef, ProficencyLevel.FULL);
        Feature expertise = proficiencyChoice(firstClass(c), 1L, ProficiencyCategory.SKILL, 1);
        expertise.setProficiencyLevel(ProficencyLevel.EXPERTISE);
        c.getPicks().add(CharacterPick.skill(c, expertise, perceptionDef));

        DerivedSheet sheet = calculator.derive(c);

        assertEquals(2 + 2 * 2, sheet.skills().get(perception).value());
        assertEquals(ProficencyLevel.EXPERTISE, sheet.skillProficiency().get(perception));
    }

    @Test
    void skillPickWithoutASkillRowIsIgnored() {
        Character c = tens();
        CharacterSkill stealth = skill(c, persistedSkill(8L, "Stealth", Ability.DEX), ProficencyLevel.NONE);
        Feature skills = proficiencyChoice(firstClass(c), 1L, ProficiencyCategory.SKILL, 2);
        c.getPicks().add(CharacterPick.skill(c, skills, persistedSkill(7L, "Perception", Ability.WIS)));

        DerivedSheet sheet = calculator.derive(c);

        assertEquals(1, sheet.skills().size());
        assertEquals(0, sheet.skills().get(stealth).value());
        assertEquals(ProficencyLevel.NONE, sheet.skillProficiency().get(stealth));
    }

    // ---- a background counts as a species does (Part C2) -----------------

    private static Background background(Character c, Feature... parts) {
        Background background = new Background();
        background.setName("Acolyte");
        background.getFeatures().addAll(List.of(parts));
        c.setLinkedBackground(background);
        return background;
    }

    @Test
    void fixedSkillsOfTheBackgroundCount() {
        Character c = character(10, 10, 10, 10, 14, 10);
        entry(c, characterClass("Fighter"), 1, true);
        SkillDefinition insightDef = persistedSkill(7L, "Insight", Ability.WIS);
        CharacterSkill insight = skill(c, insightDef, ProficencyLevel.NONE);
        background(c, feature("Skills", 1, grants("Skills", skillGrant(insightDef, ProficencyLevel.FULL))));

        DerivedSheet sheet = calculator.derive(c);

        assertEquals(ProficencyLevel.FULL, sheet.skillProficiency().get(insight));
        assertEquals(2 + 2, sheet.skills().get(insight).value());
    }

    @Test
    void languagePicksOfItsChoiceCount() {
        Character c = tens();
        Feature languages = pickCount(choice("Languages", 50L, 1, SelectionType.PROFICIENCY), 1, 1);
        languages.setProficiencyCategory(ProficiencyCategory.LANGUAGE);
        background(c, languages);
        c.getPicks().add(CharacterPick.value(c, languages, Language.DWARVISH.name()));
        // Surplus: the choice allows one.
        c.getPicks().add(CharacterPick.value(c, languages, Language.ELVISH.name()));

        assertEquals(EnumSet.of(Language.DWARVISH), calculator.derive(c).languages());
    }

    @Test
    void anOptionPicksPassivesCount() {
        Character c = character(10, 14, 10, 10, 10, 10);
        Feature choice = pickCount(choice("Upbringing", 50L, 1, SelectionType.OPTIONS), 1, 1);
        Feature guarded = option(choice, "Guarded", 51L);
        Passive plusOne = passive("Guarded", onValue(AdjustableValue.ARMOR_CLASS, flat(ModificationType.BONUS, 1)));
        plusOne.setFeature(guarded);
        guarded.getPassives().add(plusOne);
        background(c, choice);

        assertEquals(12, calculator.derive(c).armorClass().value());

        c.getPicks().add(CharacterPick.option(c, choice, guarded));

        assertEquals(13, calculator.derive(c).armorClass().value());
    }

    @Test
    void withoutBackgroundNothingChanges() {
        Character c = character(10, 10, 10, 10, 14, 10);
        c.setBackground("Acolyte");
        SkillDefinition insightDef = persistedSkill(7L, "Insight", Ability.WIS);
        CharacterSkill insight = skill(c, insightDef, ProficencyLevel.NONE);
        CharacterBackgroundReplacement stale = new CharacterBackgroundReplacement();
        stale.setCharacter(c);
        stale.setReplacedSkill(persistedSkill(8L, "Religion", Ability.INT));
        stale.setReplacementSkill(insightDef);
        c.getBackgroundReplacements().add(stale);

        DerivedSheet sheet = calculator.derive(c);

        assertEquals(ProficencyLevel.NONE, sheet.skillProficiency().get(insight));
        assertEquals(2, sheet.skills().get(insight).value());
    }

    @Test
    void replacementGrantsItsProficiency() {
        Character c = character(10, 10, 10, 10, 14, 10);
        SkillDefinition insightDef = persistedSkill(7L, "Insight", Ability.WIS);
        CharacterSkill insight = skill(c, insightDef, ProficencyLevel.NONE);
        background(c);
        CharacterBackgroundReplacement skillRow = new CharacterBackgroundReplacement();
        skillRow.setCharacter(c);
        skillRow.setReplacedSkill(persistedSkill(8L, "Religion", Ability.INT));
        skillRow.setReplacementSkill(insightDef);
        CharacterBackgroundReplacement toolRow = new CharacterBackgroundReplacement();
        toolRow.setCharacter(c);
        toolRow.setReplacedTool(ToolProficiency.LUTE.name());
        toolRow.setReplacementTool(ToolProficiency.THIEVES_TOOLS.name());
        c.getBackgroundReplacements().addAll(List.of(skillRow, toolRow));

        DerivedSheet sheet = calculator.derive(c);

        assertEquals(ProficencyLevel.FULL, sheet.skillProficiency().get(insight));
        assertEquals(EnumSet.of(ToolProficiency.THIEVES_TOOLS), sheet.toolProficiencies());
    }

    @Test
    void toolAndLanguagePicksJoinTheSets() {
        Character c = tens();
        c.getToolProficiencies().add(ToolProficiency.THIEVES_TOOLS);
        c.getLanguages().add(Language.COMMON);
        c.getLanguages().add(Language.ELVISH);
        CharacterClass bard = firstClass(c);
        Feature instrument = proficiencyChoice(bard, 1L, ProficiencyCategory.TOOL, 1);
        Feature languages = proficiencyChoice(bard, 2L, ProficiencyCategory.LANGUAGE, 2);
        c.getPicks().add(CharacterPick.value(c, instrument, "LUTE"));
        c.getPicks().add(CharacterPick.value(c, languages, Language.DWARVISH.name()));
        // Already stored: the set holds it once.
        c.getPicks().add(CharacterPick.value(c, languages, Language.ELVISH.name()));

        DerivedSheet sheet = calculator.derive(c);

        assertEquals(EnumSet.of(ToolProficiency.THIEVES_TOOLS, ToolProficiency.LUTE), sheet.toolProficiencies());
        assertEquals(EnumSet.of(Language.COMMON, Language.ELVISH, Language.DWARVISH), sheet.languages());
    }

    @Test
    void unknownPickedValueNeverThrows() {
        Character c = tens();
        Feature instruments = proficiencyChoice(firstClass(c), 1L, ProficiencyCategory.TOOL, 2);
        c.getPicks().add(CharacterPick.value(c, instruments, "BANJO"));
        c.getPicks().add(CharacterPick.value(c, instruments, "LUTE"));

        assertEquals(EnumSet.of(ToolProficiency.LUTE), calculator.derive(c).toolProficiencies());
    }

    // ---- score increases (character creation B2a) ---------------------------

    // A transient +amount on the score: a feat part's flat BONUS.
    private static void raise(Character c, AdjustableValue slot, int amount) {
        feat(c, "Boost", feature("Boost", 1, passive("Boost", onValue(slot, flat(ModificationType.BONUS, amount)))));
    }

    // A Fighter 4 whose Ability Score Improvement has its "scores" option
    // picked; returns the nested Abilities choice (two picks, repeats allowed).
    private static Feature asi(Character c) {
        CharacterClass fighter = characterClass("Fighter");
        Feature asi = pickCount(choice("Ability Score Improvement", 1L, 4, SelectionType.OPTIONS), 4, 1);
        Feature scores = option(asi, "Increase scores", 2L);
        Feature abilities = nest(scores, scoreChoice("Abilities", 3L, 4, 2));
        abilities.setAllowRepeat(true);
        fighter.getFeatures().add(asi);
        entry(c, fighter, 4, true);
        c.getPicks().add(CharacterPick.option(c, asi, scores));
        return abilities;
    }

    private static Modification capLine(Derived score) {
        return score.modifications().stream()
                .filter(m -> "Maximum 20".equals(m.getLabel())).findFirst().orElse(null);
    }

    @Test
    void speciesBonusRaisesTheScore() {
        Character c = character(10, 10, 14, 10, 10, 10);
        species(c, "Hill Dwarf", feature("Ability Score Increase", 1, passive("Ability Score Increase",
                labelled("Ability Score Increase",
                        onValue(AdjustableValue.CONSTITUTION, flat(ModificationType.BONUS, 2))))));

        Derived con = calculator.derive(c).abilityScores().get(Ability.CON);

        assertEquals(16, con.value());
        assertEquals(1, con.modifications().size());
        assertEquals(2, con.modifications().get(0).getValue());
        assertEquals(ModificationOrigin.PASSIVE, con.modifications().get(0).getOrigin());
        // D4: the breakdown names the source.
        assertEquals("Hill Dwarf: Ability Score Increase", con.modifications().get(0).getLabel());
    }

    // D4: only a score's breakdown names the source; other slots keep the effect's label.
    @Test
    void otherSlotsKeepTheEffectLabel() {
        Character c = character(10, 10, 14, 10, 10, 10);
        species(c, "Hill Dwarf", feature("Tough Skin", 1, passive("Tough Skin",
                labelled("Tough Skin", onValue(AdjustableValue.ARMOR_CLASS, flat(ModificationType.BONUS, 1))))));

        Derived ac = calculator.derive(c).armorClass();

        assertEquals("Tough Skin", ac.modifications().get(0).getLabel());
    }

    @Test
    void asiPlusOnePlusOne() {
        Character c = character(15, 14, 10, 10, 10, 10);
        Feature abilities = asi(c);
        c.getPicks().add(CharacterPick.ability(c, abilities, Ability.STR));
        c.getPicks().add(CharacterPick.ability(c, abilities, Ability.DEX));

        DerivedSheet sheet = calculator.derive(c);
        Derived str = sheet.abilityScores().get(Ability.STR);

        assertEquals(16, str.value());
        assertEquals(15, sheet.abilityScores().get(Ability.DEX).value());
        assertEquals(1, str.modifications().size());
        Modification mod = str.modifications().get(0);
        assertEquals(ModificationType.BONUS, mod.getType());
        assertEquals(ModificationOrigin.PASSIVE, mod.getOrigin());
        assertEquals(1, mod.getValue());
        assertEquals("Fighter: Ability Score Improvement", mod.getLabel());
        assertSame(abilities, mod.getSourceFeature());
        assertTrue(sheet.abilityScores().get(Ability.CON).modifications().isEmpty());
    }

    @Test
    void asiPlusTwo() {
        Character c = character(10, 10, 14, 10, 10, 10);
        Feature abilities = asi(c);
        c.getPicks().add(CharacterPick.ability(c, abilities, Ability.CON));
        c.getPicks().add(CharacterPick.ability(c, abilities, Ability.CON));

        Derived con = calculator.derive(c).abilityScores().get(Ability.CON);

        assertEquals(16, con.value());
        assertEquals(List.of(1, 1), con.modifications().stream().map(Modification::getValue).toList());
    }

    @Test
    void featPlusOne() {
        Character c = character(10, 10, 14, 10, 10, 10);
        Feature ability = scoreChoice("Ability", 5L, 1, 1);
        SheetFixtures.featAbilityPick(feat(c, "Resilient", ability), ability, Ability.CON);

        Derived con = calculator.derive(c).abilityScores().get(Ability.CON);

        assertEquals(15, con.value());
        assertEquals(1, con.modifications().size());
        assertEquals("Resilient", con.modifications().get(0).getLabel());
        assertEquals(1, con.modifications().get(0).getValue());
    }

    // ---- feats (character creation B2b) --------------------------------------

    // Resilient: +1 to the picked ability and proficiency in its saving throw.
    private static CharacterFeat resilient(Character c, Ability picked) {
        Feature ability = scoreChoice("Ability", 50L, 1, 1);
        ability.setGrantsSavingThrow(true);
        CharacterFeat row = feat(c, "Resilient", ability);
        SheetFixtures.featAbilityPick(row, ability, picked);
        return row;
    }

    // Skilled: any combination of skills and tools.
    private static Feature skilledChoice() {
        Feature selection = pickCount(choice("Proficiencies", 60L, 1, SelectionType.PROFICIENCY), 1, 3);
        selection.setProficiencyCategory(ProficiencyCategory.SKILL);
        selection.setSecondProficiencyCategory(ProficiencyCategory.TOOL);
        return selection;
    }

    @Test
    void resilientMakesTheSaveProficient() {
        Character c = character(10, 10, 14, 10, 10, 10);
        resilient(c, Ability.CON);

        DerivedSheet sheet = calculator.derive(c);

        assertTrue(sheet.savingThrowProficient().get(Ability.CON));
        // CON 15: +2, plus the proficiency bonus.
        assertEquals(2 + 2, sheet.savingThrows().get(Ability.CON).value());
        assertFalse(sheet.savingThrowProficient().get(Ability.WIS));
        assertEquals(0, sheet.savingThrows().get(Ability.WIS).value());
    }

    @Test
    void skilledSkillAndToolPicksShow() {
        Character c = tens();
        SkillDefinition stealthDef = skillDefinition("Stealth", Ability.DEX);
        CharacterSkill stealth = skill(c, stealthDef, ProficencyLevel.NONE);
        Feature selection = skilledChoice();
        CharacterFeat row = feat(c, "Skilled", selection);
        SheetFixtures.featSkillPick(row, selection, stealthDef);
        SheetFixtures.featValuePick(row, selection, "LUTE");

        DerivedSheet sheet = calculator.derive(c);

        assertEquals(ProficencyLevel.FULL, sheet.skillProficiency().get(stealth));
        assertEquals(2, sheet.skills().get(stealth).value());
        assertEquals(EnumSet.of(ToolProficiency.LUTE), sheet.toolProficiencies());
    }

    // F4: a Fighter of `level` whose ASI's "Feat" option is picked, with
    // Resilient (CON) and Skilled (Stealth, Lute) on its FEAT choice.
    private static CharacterSkill featsOnTheAsi(Character c, int level) {
        CharacterClass fighter = characterClass("Fighter");
        Feature asi = pickCount(choice("Ability Score Improvement", 1L, 4, SelectionType.OPTIONS), 4, 1);
        Feature featOption = option(asi, "Feat", 2L);
        Feature featChoice = SheetFixtures.featChoice(featOption, 3L, 4);
        fighter.getFeatures().add(asi);
        entry(c, fighter, level, true);
        c.getPicks().add(CharacterPick.option(c, asi, featOption));
        SkillDefinition stealthDef = skillDefinition("Stealth", Ability.DEX);
        CharacterSkill stealth = skill(c, stealthDef, ProficencyLevel.NONE);
        resilient(c, Ability.CON).setChoiceFeature(featChoice);
        Feature selection = skilledChoice();
        CharacterFeat skilled = feat(c, "Skilled", selection);
        skilled.setChoiceFeature(featChoice);
        SheetFixtures.featSkillPick(skilled, selection, stealthDef);
        SheetFixtures.featValuePick(skilled, selection, "LUTE");
        return stealth;
    }

    @Test
    void featOnAClosedChoiceChangesNothing() {
        Character c = character(10, 10, 14, 10, 10, 10);
        CharacterSkill stealth = featsOnTheAsi(c, 3);

        DerivedSheet sheet = calculator.derive(c);

        assertEquals(14, sheet.abilityScores().get(Ability.CON).value());
        assertTrue(sheet.abilityScores().get(Ability.CON).modifications().isEmpty());
        assertFalse(sheet.savingThrowProficient().get(Ability.CON));
        assertEquals(2, sheet.savingThrows().get(Ability.CON).value());
        assertEquals(ProficencyLevel.NONE, sheet.skillProficiency().get(stealth));
        assertTrue(sheet.toolProficiencies().isEmpty());
    }

    @Test
    void featOnAnOpenChoiceCounts() {
        Character c = character(10, 10, 14, 10, 10, 10);
        CharacterSkill stealth = featsOnTheAsi(c, 4);

        DerivedSheet sheet = calculator.derive(c);

        assertEquals(15, sheet.abilityScores().get(Ability.CON).value());
        assertTrue(sheet.savingThrowProficient().get(Ability.CON));
        assertEquals(ProficencyLevel.FULL, sheet.skillProficiency().get(stealth));
        assertEquals(EnumSet.of(ToolProficiency.LUTE), sheet.toolProficiencies());
    }

    @Test
    void capAtTwenty() {
        Character c = character(19, 10, 10, 10, 10, 10);
        Feature abilities = asi(c);
        c.getPicks().add(CharacterPick.ability(c, abilities, Ability.STR));
        c.getPicks().add(CharacterPick.ability(c, abilities, Ability.STR));

        Derived str = calculator.derive(c).abilityScores().get(Ability.STR);

        assertEquals(20, str.value());
        Modification cap = capLine(str);
        assertEquals(-1, cap.getValue());
        assertEquals(ModificationType.BONUS, cap.getType());
        assertEquals(ModificationOrigin.PASSIVE, cap.getOrigin());
        assertSame(cap, str.modifications().get(str.modifications().size() - 1));
    }

    @Test
    void baseAtTwentyOrAboveIgnoresIncreases() {
        Character c = character(22, 10, 10, 10, 10, 10);
        raise(c, AdjustableValue.STRENGTH, 2);

        Derived str = calculator.derive(c).abilityScores().get(Ability.STR);

        assertEquals(22, str.value());
        assertEquals(-2, capLine(str).getValue());
    }

    // The player's own rows (any label but the import adjustment's) apply after the cap.
    @Test
    void otherManualRowsStayOutsideTheCap() {
        Character c = character(19, 10, 10, 10, 10, 10);
        raise(c, AdjustableValue.STRENGTH, 2);
        manualValueMod(c, AdjustableValue.STRENGTH, ModificationType.BONUS, 2).setLabel("Belt");

        Derived str = calculator.derive(c).abilityScores().get(Ability.STR);

        assertEquals(22, str.value());
        assertEquals(-1, capLine(str).getValue());
    }

    private static CharacterValueModification importAdjustment(Character c, AdjustableValue slot, int value) {
        CharacterValueModification row = manualValueMod(c, slot, ModificationType.BONUS, value);
        row.setLabel("Imported adjustment");
        return row;
    }

    // Final-review ruling: the import adjustment counts inside the capped sum,
    // so it offsets the whole increase, also right below 20.
    @Test
    void importAdjustmentOffsetsAnIncrease() {
        Character c = character(16, 19, 10, 10, 10, 10);
        raise(c, AdjustableValue.STRENGTH, 2);
        raise(c, AdjustableValue.DEXTERITY, 2);
        importAdjustment(c, AdjustableValue.STRENGTH, -2);
        importAdjustment(c, AdjustableValue.DEXTERITY, -2);

        DerivedSheet sheet = calculator.derive(c);

        assertEquals(16, sheet.abilityScores().get(Ability.STR).value());
        assertNull(capLine(sheet.abilityScores().get(Ability.STR)));
        assertEquals(19, sheet.abilityScores().get(Ability.DEX).value());
        assertNull(capLine(sheet.abilityScores().get(Ability.DEX)));
    }

    // D13: a pick made after the import applies on top of the offset increase.
    @Test
    void importAdjustmentIsInsideTheCap() {
        Character c = character(18, 10, 10, 10, 10, 10);
        raise(c, AdjustableValue.STRENGTH, 2);
        importAdjustment(c, AdjustableValue.STRENGTH, -2);
        Feature abilities = asi(c);
        c.getPicks().add(CharacterPick.ability(c, abilities, Ability.STR));
        c.getPicks().add(CharacterPick.ability(c, abilities, Ability.STR));

        Derived str = calculator.derive(c).abilityScores().get(Ability.STR);

        assertEquals(20, str.value());
        assertNull(capLine(str));
    }

    @Test
    void importAdjustmentPlusPickIsCappedAtTwenty() {
        Character c = character(19, 10, 10, 10, 10, 10);
        raise(c, AdjustableValue.STRENGTH, 2);
        importAdjustment(c, AdjustableValue.STRENGTH, -2);
        Feature abilities = asi(c);
        c.getPicks().add(CharacterPick.ability(c, abilities, Ability.STR));
        c.getPicks().add(CharacterPick.ability(c, abilities, Ability.STR));

        Derived str = calculator.derive(c).abilityScores().get(Ability.STR);

        assertEquals(20, str.value());
        assertEquals(-1, capLine(str).getValue());
        assertSame(capLine(str), str.modifications().get(str.modifications().size() - 1));
    }

    // An adjustment that outweighs the increases is a net penalty: applied in full, never capped.
    @Test
    void importAdjustmentBelowTheIncreasesIsNotCapped() {
        Character c = character(20, 10, 10, 10, 10, 10);
        raise(c, AdjustableValue.STRENGTH, 2);
        importAdjustment(c, AdjustableValue.STRENGTH, -3);

        Derived str = calculator.derive(c).abilityScores().get(Ability.STR);

        assertEquals(19, str.value());
        assertNull(capLine(str));
    }

    @Test
    void negativePassiveIsNotCapped() {
        Character c = character(20, 10, 10, 10, 10, 10);
        raise(c, AdjustableValue.STRENGTH, -2);

        Derived str = calculator.derive(c).abilityScores().get(Ability.STR);

        assertEquals(18, str.value());
        assertNull(capLine(str));
    }

    @Test
    void overrideWins() {
        Character c = character(15, 10, 10, 10, 10, 10);
        raise(c, AdjustableValue.STRENGTH, 2);
        feat(c, "Giant's Belt", feature("Giant's Belt", 1, passive("Giant's Belt",
                onValue(AdjustableValue.STRENGTH, flat(ModificationType.OVERRIDE, 25)))));

        Derived str = calculator.derive(c).abilityScores().get(Ability.STR);

        assertEquals(25, str.value());
        assertNull(capLine(str));
    }

    @Test
    void setBaseReplacesTheBaseBeforeIncreases() {
        Character c = character(10, 10, 10, 10, 10, 10);
        feat(c, "Gauntlets", feature("Gauntlets", 1, passive("Gauntlets",
                onValue(AdjustableValue.STRENGTH, flat(ModificationType.SET_BASE, 19)))));
        raise(c, AdjustableValue.STRENGTH, 2);

        Derived str = calculator.derive(c).abilityScores().get(Ability.STR);

        assertEquals(20, str.value());
        assertEquals(-1, capLine(str).getValue());
    }

    @Test
    void increasedScoreFeedsEverything() {
        Character c = character(10, 14, 14, 10, 10, 10);
        entry(c, withHitDie("Fighter", Die.D10), 1, true);
        raise(c, AdjustableValue.CONSTITUTION, 2);
        raise(c, AdjustableValue.DEXTERITY, 2);

        DerivedSheet sheet = calculator.derive(c);

        assertEquals(10 + 3, sheet.maxHp().value());
        assertEquals(3, sheet.savingThrows().get(Ability.CON).value());
        assertEquals(10 + 3, sheet.armorClass().value());
        assertEquals(3, sheet.initiative().value());
    }

    // P1: every value other than a score reads the derived score.
    @Test
    void abilityModifierEffectsReadTheDerivedScore() {
        Character c = character(10, 10, 10, 10, 14, 10);
        raise(c, AdjustableValue.WISDOM, 2);
        feat(c, "Wise Guard", feature("Wise Guard", 1, passive("Wise Guard",
                onValue(AdjustableValue.ARMOR_CLASS, abilityModifier(ModificationType.BONUS, Ability.WIS)))));

        Derived ac = calculator.derive(c).armorClass();

        assertEquals(1, ac.modifications().size());
        assertEquals(3, ac.modifications().get(0).getValue());
        assertEquals(10 + 3, ac.value());
    }

    // P2: while the scores are being derived only the stored ones exist --
    // also for a score derived after the one it reads (STR comes before DEX).
    @Test
    void scoreEffectsReadStoredScores() {
        Character c = character(14, 10, 10, 10, 10, 10);
        raise(c, AdjustableValue.STRENGTH, 2);
        feat(c, "Strong Reflexes", feature("Strong Reflexes", 1, passive("Strong Reflexes",
                onValue(AdjustableValue.DEXTERITY, abilityModifier(ModificationType.BONUS, Ability.STR)))));

        DerivedSheet sheet = calculator.derive(c);

        assertEquals(16, sheet.abilityScores().get(Ability.STR).value());
        Derived dex = sheet.abilityScores().get(Ability.DEX);
        assertEquals(1, dex.modifications().size());
        assertEquals(2, dex.modifications().get(0).getValue());
        assertEquals(12, dex.value());
    }

    @Test
    void characterWithoutIncreasesIsUnchanged() {
        Character c = character(8, 12, 15, 10, 13, 20);
        entry(c, characterClass("Fighter", Ability.STR, Ability.CON), 5, true);
        CharacterValueModification manual = manualValueMod(c, AdjustableValue.STRENGTH, ModificationType.BONUS, 2);

        DerivedSheet sheet = calculator.derive(c);

        int[] expected = {10, 12, 15, 10, 13, 20};
        for (Ability a : Ability.values()) {
            Derived score = sheet.abilityScores().get(a);
            assertEquals(expected[a.ordinal()], score.value(), a.name());
            assertNull(capLine(score), a.name());
        }
        assertEquals(List.of(manual), sheet.abilityScores().get(Ability.STR).modifications());
        assertTrue(sheet.abilityScores().get(Ability.CHA).modifications().isEmpty());
    }
}
