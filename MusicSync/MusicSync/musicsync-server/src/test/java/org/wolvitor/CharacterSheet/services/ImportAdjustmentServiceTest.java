package org.wolvitor.CharacterSheet.services;

import org.junit.jupiter.api.Test;
import org.wolvitor.CharacterSheet.derived.DerivedEntry;
import org.wolvitor.CharacterSheet.derived.DerivedSheet;
import org.wolvitor.CharacterSheet.derived.ImportedValues;
import org.wolvitor.CharacterSheet.derived.SheetCalculator;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterFeat;
import org.wolvitor.CharacterSheet.entities.CharacterSkill;
import org.wolvitor.CharacterSheet.entities.SenseEntry;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.CharacterSheet.entities.SpeedEntry;
import org.wolvitor.CharacterSheet.entities.CharacterPick;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.Modifications.entities.CharacterValueModification;
import org.wolvitor.Modifications.entities.Modification;
import org.wolvitor.Modifications.entities.SavingThrowModification;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AdjustableValue;
import org.wolvitor.enums.Die;
import org.wolvitor.enums.ModificationOrigin;
import org.wolvitor.enums.ModificationType;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.SelectionType;
import org.wolvitor.enums.SenseType;
import org.wolvitor.enums.SpeedType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.characterClass;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.choice;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.entry;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.feat;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.featAbilityPick;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.feature;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.pickCount;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.scoreChoice;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.flat;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.manualValueMod;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.onSense;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.nest;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.onValue;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.option;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.onSkill;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.onSpeed;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.passive;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.senseEntry;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.skill;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.skillDefinition;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.species;
import static org.wolvitor.CharacterSheet.derived.SheetFixtures.speedEntry;

// D4: the difference between the pre-epic display (stored columns) and the
// derived value becomes one MANUAL BONUS "Imported adjustment" row.
class ImportAdjustmentServiceTest {

    private final SheetCalculator calculator = new SheetCalculator();
    private final ImportAdjustmentService service = new ImportAdjustmentService(calculator);

    private final SkillDefinition perceptionDef = skillDefinition("Perception", Ability.WIS);
    private final SkillDefinition insightDef = skillDefinition("Insight", Ability.WIS);
    private final SkillDefinition investigationDef = skillDefinition("Investigation", Ability.INT);
    private final SkillDefinition athleticsDef = skillDefinition("Athletics", Ability.STR);

    // A level-1 d8 character whose stored columns equal what SheetCalculator derives:
    // mods STR 0, DEX +2, CON +1, INT 0, WIS +1, CHA -1; PB 2; STR save proficient.
    private Character consistentCharacter() {
        Character c = new Character();
        c.setImported(true);
        c.setStrength(10);
        c.setDexterity(14);
        c.setConstitution(12);
        c.setIntelligence(10);
        c.setWisdom(13);
        c.setCharisma(8);
        c.setSavingThrowStrength(0);
        c.setSavingThrowDexterity(2);
        c.setSavingThrowConstitution(1);
        c.setSavingThrowIntelligence(0);
        c.setSavingThrowWisdom(1);
        c.setSavingThrowCharisma(-1);
        c.setSavingThrowStrengthProficient(true);
        c.setProficiencyBonus(2);

        CharacterClass cls = characterClass("Rogue");
        cls.setHitDie(Die.D8);
        entry(c, cls, 1, true);

        skill(c, perceptionDef, ProficencyLevel.FULL);   // 1 + 2 = 3
        skill(c, insightDef, ProficencyLevel.NONE);      // 1
        skill(c, investigationDef, ProficencyLevel.NONE); // 0
        skill(c, athleticsDef, ProficencyLevel.NONE);    // 0

        c.setArmorClass(12);
        c.setInitiative(2);
        c.setMaxHp(9);
        c.setPassivePerception(13);
        c.setPassiveInsight(11);
        c.setPassiveInvestigation(10);
        speedEntry(c, SpeedType.WALKING, 30);
        return c;
    }

    @Test
    void noAdjustmentWhenDerivedMatches() {
        Character c = consistentCharacter();

        service.apply(c, ImportedValues.fromStoredColumns(c));

        assertThat(labelRows(c)).isEmpty();
    }

    @Test
    void proficiencyBonusIsAdjustedFirst() {
        Character c = consistentCharacter();
        c.getClasses().get(0).setLevel(null); // unparsed: derived PB 2, HP no longer derivable from levels
        c.setMaxHp(null);
        c.setProficiencyBonus(3);
        // The pre-epic display reads the stored PB 3: STR save 0 + 3, Perception 1 + 3.
        c.setPassivePerception(14);

        service.apply(c, ImportedValues.fromStoredColumns(c));

        assertThat(c.getValueModifications())
                .extracting(CharacterValueModification::getSlot, Modification::getType, Modification::getValue)
                .containsExactly(tuple(AdjustableValue.PROFICIENCY_BONUS, ModificationType.BONUS, 1));
        assertThat(c.getSavingThrowModifications()).isEmpty();
        assertThat(skillNamed(c, "Perception").getModifications()).isEmpty();
        DerivedSheet sheet = calculator.derive(c);
        assertThat(sheet.proficiencyBonus().value()).isEqualTo(3);
        assertThat(sheet.savingThrows().get(Ability.STR).value()).isEqualTo(3);
        assertThat(sheet.passivePerception().value()).isEqualTo(14);
    }

    @Test
    void armorClassDifferenceBecomesOneRow() {
        Character c = consistentCharacter();
        c.setArmorClass(18);

        service.apply(c, ImportedValues.fromStoredColumns(c));

        assertThat(labelRows(c)).hasSize(1);
        CharacterValueModification row = c.getValueModifications().get(0);
        assertThat(row.getSlot()).isEqualTo(AdjustableValue.ARMOR_CLASS);
        assertThat(row.getType()).isEqualTo(ModificationType.BONUS);
        assertThat(row.getOrigin()).isEqualTo(ModificationOrigin.MANUAL);
        assertThat(row.getLabel()).isEqualTo(ImportAdjustmentService.LABEL);
        assertThat(row.getValue()).isEqualTo(6);
        assertThat(row.getCharacter()).isSameAs(c);
        assertThat(calculator.derive(c).armorClass().value()).isEqualTo(18);
    }

    @Test
    void saveSkillInitiativeHpAndPassivesAreAdjusted() {
        Character c = consistentCharacter();
        c.setInitiative(5);          // derived 2 -> +3
        c.setMaxHp(12);              // derived 9 -> +3
        c.setSavingThrowWisdom(3);   // pre-epic display 3, derived 1 -> +2
        c.setPassiveInsight(15);     // derived 11 -> +4
        // A species passive the PDF didn't count: derived Perception 3 + 2 = 5 -> -2.
        // Passive Perception (13) then matches again, because passives are compared last.
        species(c, "Elf", feature("Keen Senses", 1,
                passive("Keen Senses", onSkill(perceptionDef, flat(ModificationType.BONUS, 2)))));

        service.apply(c, ImportedValues.fromStoredColumns(c));

        assertThat(c.getValueModifications())
                .extracting(CharacterValueModification::getSlot, Modification::getValue)
                .containsExactlyInAnyOrder(
                        tuple(AdjustableValue.INITIATIVE, 3),
                        tuple(AdjustableValue.MAX_HP, 3),
                        tuple(AdjustableValue.PASSIVE_INSIGHT, 4));
        assertThat(c.getSavingThrowModifications()).singleElement().satisfies(m -> {
            assertThat(m.getAbility()).isEqualTo(Ability.WIS);
            assertThat(m.getValue()).isEqualTo(2);
            assertThat(m.getCharacter()).isSameAs(c);
            assertThat(m.getLabel()).isEqualTo(ImportAdjustmentService.LABEL);
        });
        CharacterSkill perception = skillNamed(c, "Perception");
        assertThat(perception.getModifications()).singleElement().satisfies(m -> {
            assertThat(m.getValue()).isEqualTo(-2);
            assertThat(m.getCharacterSkill()).isSameAs(perception);
            assertThat(m.getLabel()).isEqualTo(ImportAdjustmentService.LABEL);
        });
        assertThat(labelRows(c)).hasSize(5);

        DerivedSheet sheet = calculator.derive(c);
        assertThat(sheet.initiative().value()).isEqualTo(5);
        assertThat(sheet.maxHp().value()).isEqualTo(12);
        assertThat(sheet.savingThrows().get(Ability.WIS).value()).isEqualTo(3);
        assertThat(sheet.skills().get(perception).value()).isEqualTo(3);
        assertThat(sheet.passivePerception().value()).isEqualTo(13);
        assertThat(sheet.passiveInsight().value()).isEqualTo(15);
    }

    @Test
    void speedDifferenceGoesOnTheEntry() {
        Character c = consistentCharacter();
        SpeedEntry walking = c.getSpeeds().get(0);
        walking.setBaseValue(35);
        SenseEntry darkvision = senseEntry(c, SenseType.DARKVISION, 120);
        species(c, "Elf", feature("Traits", 1, passive("Traits",
                onSpeed(SpeedType.WALKING, flat(ModificationType.SET_BASE, 30)),
                onSense(SenseType.DARKVISION, flat(ModificationType.SET_BASE, 60)))));

        service.apply(c, ImportedValues.fromStoredColumns(c));

        assertThat(walking.getModifications()).singleElement().satisfies(m -> {
            assertThat(m.getType()).isEqualTo(ModificationType.BONUS);
            assertThat(m.getOrigin()).isEqualTo(ModificationOrigin.MANUAL);
            assertThat(m.getLabel()).isEqualTo(ImportAdjustmentService.LABEL);
            assertThat(m.getValue()).isEqualTo(5);
            assertThat(m.getSpeedEntry()).isSameAs(walking);
        });
        assertThat(darkvision.getModifications()).singleElement().satisfies(m -> {
            assertThat(m.getValue()).isEqualTo(60);
            assertThat(m.getSenseEntry()).isSameAs(darkvision);
        });
        assertThat(labelRows(c)).hasSize(2);

        DerivedSheet sheet = calculator.derive(c);
        assertThat(sheet.speeds()).extracting(DerivedEntry::type, e -> e.derived().value())
                .containsExactly(tuple(SpeedType.WALKING, 35));
        assertThat(sheet.senses()).extracting(DerivedEntry::type, e -> e.derived().value())
                .containsExactly(tuple(SenseType.DARKVISION, 120));
    }

    @Test
    void applyingTwiceDoesNotDuplicate() {
        Character c = consistentCharacter();
        c.setArmorClass(18);
        c.setSavingThrowWisdom(3);
        c.getSpeeds().get(0).setBaseValue(35);
        species(c, "Elf", feature("Traits", 1, passive("Traits",
                onSpeed(SpeedType.WALKING, flat(ModificationType.SET_BASE, 30)),
                onSkill(perceptionDef, flat(ModificationType.BONUS, 2)))));
        // A player's own MANUAL row: never touched by the adjustment.
        CharacterValueModification own = manualValueMod(c, AdjustableValue.ARMOR_CLASS, ModificationType.BONUS, 1);
        ImportedValues imported = ImportedValues.fromStoredColumns(c);

        service.apply(c, imported);
        List<Modification> first = labelRows(c);
        service.apply(c, imported);

        assertThat(first).hasSize(4);
        assertThat(labelRows(c)).hasSize(4)
                .extracting(Modification::getValue)
                .containsExactlyInAnyOrderElementsOf(first.stream().map(Modification::getValue).toList());
        assertThat(c.getValueModifications()).contains(own);
        DerivedSheet sheet = calculator.derive(c);
        assertThat(sheet.armorClass().value()).isEqualTo(18);
        assertThat(sheet.savingThrows().get(Ability.WIS).value()).isEqualTo(3);
        assertThat(sheet.skills().get(skillNamed(c, "Perception")).value()).isEqualTo(3);
        assertThat(sheet.speeds().get(0).derived().value()).isEqualTo(35);
    }

    @Test
    void nullImportedValuesAreSkipped() {
        // Imported null, derived present: nothing to preserve.
        Character c = consistentCharacter();
        service.apply(c, new ImportedValues(Map.of(), null, Map.of(), Map.of(), null, null, null, null, null, null,
                Map.of(), Map.of()));
        assertThat(labelRows(c)).isEmpty();

        // Imported present, derived null (no DEX / CON / WIS / INT): nothing to adjust against.
        Character blank = new Character();
        blank.setArmorClass(18);
        blank.setInitiative(3);
        blank.setMaxHp(40);
        blank.setPassivePerception(15);
        blank.setSavingThrowDexterity(2);
        service.apply(blank, ImportedValues.fromStoredColumns(blank));
        assertThat(labelRows(blank)).isEmpty();
    }

    @Test
    void fromStoredColumnsRecomputesThePreEpicDisplay() {
        Character c = consistentCharacter();
        skillNamed(c, "Athletics").setProficiency(ProficencyLevel.EXPERTISE);
        c.setSavingThrowIntelligence(null);

        c.setCharisma(null);

        ImportedValues v = ImportedValues.fromStoredColumns(c);

        assertThat(v.abilityScores()).containsOnly(Map.entry(Ability.STR, 10), Map.entry(Ability.DEX, 14),
                Map.entry(Ability.CON, 12), Map.entry(Ability.INT, 10), Map.entry(Ability.WIS, 13));
        assertThat(v.proficiencyBonus()).isEqualTo(2);
        assertThat(v.savingThrows()).containsEntry(Ability.STR, 2).containsEntry(Ability.DEX, 2)
                .doesNotContainKey(Ability.INT);
        assertThat(v.skills().get(skillNamed(c, "Perception"))).isEqualTo(3);
        assertThat(v.skills().get(skillNamed(c, "Athletics"))).isEqualTo(4);
        assertThat(v.armorClass()).isEqualTo(12);
        assertThat(v.speeds()).containsExactly(Map.entry(SpeedType.WALKING, 30));
        assertThat(v.senses()).isEmpty();
    }

    // B2a D10: the imported flag decides, not the presence of adjustment rows.
    @Test
    void retargetUsesTheFlag() {
        Character imported = consistentCharacter();
        imported.setInitiative(6); // derived 2; no adjustment row exists yet

        assertThat(service.retargetIfImported(imported)).isTrue();

        assertThat(imported.getValueModifications())
                .extracting(CharacterValueModification::getSlot, Modification::getValue)
                .containsExactly(tuple(AdjustableValue.INITIATIVE, 4));
        assertThat(calculator.derive(imported).initiative().value()).isEqualTo(6);

        Character nativeCharacter = consistentCharacter();
        nativeCharacter.setImported(false);
        nativeCharacter.setArmorClass(18); // differs, but a native character is derived
        CharacterValueModification own = manualValueMod(nativeCharacter, AdjustableValue.ARMOR_CLASS,
                ModificationType.BONUS, 1);

        assertThat(service.retargetIfImported(nativeCharacter)).isFalse();

        assertThat(labelRows(nativeCharacter)).isEmpty();
        assertThat(nativeCharacter.getValueModifications()).containsExactly(own);
        assertThat(calculator.derive(nativeCharacter).armorClass().value()).isEqualTo(13);
        assertThat(service.retargetIfImported(null)).isFalse();
    }

    // ---- B2a D11/D12: ability scores ---------------------------------------

    private static Feature conIncrease() {
        return feature("Ability Score Increase", 1, passive("Ability Score Increase",
                onValue(AdjustableValue.CONSTITUTION, flat(ModificationType.BONUS, 2))));
    }

    // consistentCharacter() with the given CON: the stored columns that read CON move with it.
    private Character consistentCharacterWithCon(int con) {
        Character c = consistentCharacter();
        int mod = Math.floorDiv(con - 10, 2);
        c.setConstitution(con);
        c.setSavingThrowConstitution(mod);
        c.setMaxHp(8 + mod);
        return c;
    }

    // Every value the import preserves shows its imported number.
    private void assertShowsTheImportedNumbers(Character c) {
        ImportedValues imported = ImportedValues.fromStoredColumns(c);
        DerivedSheet sheet = calculator.derive(c);
        assertThat(imported.abilityScores()).hasSize(6);
        imported.abilityScores().forEach((ability, score) ->
                assertThat(sheet.abilityScores().get(ability).value()).as("score %s", ability).isEqualTo(score));
        assertThat(sheet.proficiencyBonus().value()).isEqualTo(imported.proficiencyBonus());
        assertThat(imported.savingThrows()).hasSize(6);
        imported.savingThrows().forEach((ability, save) ->
                assertThat(sheet.savingThrows().get(ability).value()).as("save %s", ability).isEqualTo(save));
        assertThat(imported.skills()).hasSize(4);
        imported.skills().forEach((skill, value) ->
                assertThat(sheet.skills().get(skill).value())
                        .as("skill %s", skill.getSkillDefinition().getName()).isEqualTo(value));
        assertThat(sheet.initiative().value()).isEqualTo(imported.initiative());
        assertThat(sheet.armorClass().value()).isEqualTo(imported.armorClass());
        assertThat(sheet.maxHp().value()).isEqualTo(imported.maxHp());
        assertThat(sheet.passivePerception().value()).isEqualTo(imported.passivePerception());
        assertThat(sheet.passiveInsight().value()).isEqualTo(imported.passiveInsight());
        assertThat(sheet.passiveInvestigation().value()).isEqualTo(imported.passiveInvestigation());
        assertThat(sheet.speeds()).extracting(DerivedEntry::type, e -> e.derived().value())
                .containsExactly(tuple(SpeedType.WALKING, imported.speeds().get(SpeedType.WALKING)));
    }

    @Test
    void applyOffsetsASpeciesIncrease() {
        Character c = consistentCharacterWithCon(16); // the PDF's final score
        species(c, "Hill Dwarf", conIncrease());
        assertThat(calculator.derive(c).abilityScores().get(Ability.CON).value()).isEqualTo(18);

        service.apply(c, ImportedValues.fromStoredColumns(c));

        assertThat(labelRows(c)).hasSize(1);
        assertThat(c.getValueModifications())
                .extracting(CharacterValueModification::getSlot, Modification::getType, Modification::getValue)
                .containsExactly(tuple(AdjustableValue.CONSTITUTION, ModificationType.BONUS, -2));
        DerivedSheet sheet = calculator.derive(c);
        assertThat(sheet.abilityScores().get(Ability.CON).value()).isEqualTo(16);
        assertThat(sheet.savingThrows().get(Ability.CON).value()).isEqualTo(3);
        assertThat(sheet.maxHp().value()).isEqualTo(11);
        assertShowsTheImportedNumbers(c);
    }

    @Test
    void applyOffsetsAFeatPlusOne() {
        Character c = consistentCharacterWithCon(16);
        Feature ability = scoreChoice("Ability", 1L, 1, 1);
        featAbilityPick(feat(c, "Resilient", ability), ability, Ability.CON);
        assertThat(calculator.derive(c).abilityScores().get(Ability.CON).value()).isEqualTo(17);

        service.apply(c, ImportedValues.fromStoredColumns(c));

        assertThat(labelRows(c)).hasSize(1);
        assertThat(c.getValueModifications())
                .extracting(CharacterValueModification::getSlot, Modification::getValue)
                .containsExactly(tuple(AdjustableValue.CONSTITUTION, -1));
        assertShowsTheImportedNumbers(c);
    }

    @Test
    void noScoreRowWhenNothingIncreases() {
        Character c = consistentCharacter();
        c.setArmorClass(18);
        species(c, "Elf", feature("Keen Senses", 1));

        service.apply(c, ImportedValues.fromStoredColumns(c));

        assertThat(c.getValueModifications()).extracting(CharacterValueModification::getSlot)
                .containsExactly(AdjustableValue.ARMOR_CLASS);
        assertShowsTheImportedNumbers(c);
    }

    // An increase has no effect on a base of 20 or more, so nothing needs offsetting.
    @Test
    void importedScoreOfTwentyOrMoreNeedsNoRow() {
        for (int stored : new int[] {20, 22}) {
            Character c = consistentCharacterWithCon(stored);
            species(c, "Hill Dwarf", conIncrease());

            service.apply(c, ImportedValues.fromStoredColumns(c));

            assertThat(labelRows(c)).as("stored %d", stored).isEmpty();
            assertThat(calculator.derive(c).abilityScores().get(Ability.CON).value()).isEqualTo(stored);
            assertShowsTheImportedNumbers(c);
        }
    }

    // Final-review ruling: the row sits inside the cap and offsets the whole
    // (uncapped) increase, so a later pick has room up to 20.
    @Test
    void applyOffsetsTheWholeIncreaseRightBelowTwenty() {
        Character c = consistentCharacterWithCon(19);
        species(c, "Hill Dwarf", conIncrease());
        assertThat(calculator.derive(c).abilityScores().get(Ability.CON).value()).isEqualTo(20);

        service.apply(c, ImportedValues.fromStoredColumns(c));

        assertThat(c.getValueModifications())
                .extracting(CharacterValueModification::getSlot, Modification::getValue)
                .containsExactly(tuple(AdjustableValue.CONSTITUTION, -2));
        assertThat(calculator.derive(c).abilityScores().get(Ability.CON).value()).isEqualTo(19);
        assertShowsTheImportedNumbers(c);
    }

    // A penalty effect is offset too, also on a stored 20 (a negative sum is never capped).
    @Test
    void applyOffsetsANegativeIncrease() {
        for (int stored : new int[] {14, 20}) {
            Character c = consistentCharacterWithCon(stored);
            species(c, "Frail Folk", feature("Frail", 1, passive("Frail",
                    onValue(AdjustableValue.CONSTITUTION, flat(ModificationType.BONUS, -2)))));
            assertThat(calculator.derive(c).abilityScores().get(Ability.CON).value()).isEqualTo(stored - 2);

            service.apply(c, ImportedValues.fromStoredColumns(c));

            assertThat(c.getValueModifications())
                    .extracting(CharacterValueModification::getSlot, Modification::getValue)
                    .containsExactly(tuple(AdjustableValue.CONSTITUTION, 2));
            assertShowsTheImportedNumbers(c);
        }
    }

    // A SET_BASE effect moves the score away from the stored one beyond the
    // increases: the row carries the rest of the difference.
    @Test
    void applyStillShowsTheStoredScoreUnderASetBase() {
        Character c = consistentCharacter(); // stored CON 12
        species(c, "Hill Dwarf", conIncrease());
        feat(c, "Amulet", feature("Amulet", 1, passive("Amulet",
                onValue(AdjustableValue.CONSTITUTION, flat(ModificationType.SET_BASE, 19)))));
        assertThat(calculator.derive(c).abilityScores().get(Ability.CON).value()).isEqualTo(20);

        service.apply(c, ImportedValues.fromStoredColumns(c));

        assertThat(c.getValueModifications())
                .extracting(CharacterValueModification::getSlot, Modification::getValue)
                .containsExactly(tuple(AdjustableValue.CONSTITUTION, -9));
        assertShowsTheImportedNumbers(c);
    }

    // The Rogue's level-1 Ability Score Improvement with its "scores" option
    // picked; returns the nested Abilities choice (two picks, repeats allowed).
    private static Feature asi(Character c) {
        Feature asi = pickCount(choice("Ability Score Improvement", 11L, 1, SelectionType.OPTIONS), 1, 1);
        Feature scores = option(asi, "Increase scores", 12L);
        Feature abilities = nest(scores, scoreChoice("Abilities", 13L, 1, 2));
        abilities.setAllowRepeat(true);
        c.getClasses().get(0).getLinkedClass().getFeatures().add(asi);
        c.getPicks().add(CharacterPick.option(c, asi, scores));
        return abilities;
    }

    // D13: a pick made after the import raises the score by one per pick, up to 20.
    @Test
    void newPickAppliesOnTopOfAnOffsetIncrease() {
        int[][] storedAndExpected = {{18, 20}, {17, 19}, {19, 20}, {12, 14}};
        for (int[] row : storedAndExpected) {
            Character c = consistentCharacterWithCon(row[0]);
            species(c, "Hill Dwarf", conIncrease());
            Feature abilities = asi(c);
            service.apply(c, ImportedValues.fromStoredColumns(c));
            assertThat(calculator.derive(c).abilityScores().get(Ability.CON).value()).isEqualTo(row[0]);

            c.getPicks().add(CharacterPick.ability(c, abilities, Ability.CON));
            assertThat(calculator.derive(c).abilityScores().get(Ability.CON).value())
                    .as("stored %d, one pick", row[0]).isEqualTo(Math.min(20, row[0] + 1));
            c.getPicks().add(CharacterPick.ability(c, abilities, Ability.CON));

            assertThat(calculator.derive(c).abilityScores().get(Ability.CON).value())
                    .as("stored %d, two picks", row[0]).isEqualTo(row[1]);
            assertThat(c.getValueModifications())
                    .extracting(CharacterValueModification::getSlot, Modification::getValue)
                    .containsExactly(tuple(AdjustableValue.CONSTITUTION, -2));
        }
    }

    // The whole rule over every stored score and increase: the sheet shows the
    // stored score, the row is minus the increase (none from 20 on unless the
    // increase is a penalty), and each later pick raises the score by one up to 20.
    @Test
    void storedScoreIsShownAndPicksCountForEveryScoreAndIncrease() {
        for (int stored = 1; stored <= 24; stored++) {
            for (int increase = -3; increase <= 4; increase++) {
                String scenario = "stored " + stored + ", increase " + increase;
                Character c = consistentCharacterWithCon(stored);
                species(c, "Folk", feature("Trait", 1, passive("Trait",
                        onValue(AdjustableValue.CONSTITUTION, flat(ModificationType.BONUS, increase)))));
                Feature abilities = asi(c);

                service.apply(c, ImportedValues.fromStoredColumns(c));

                boolean offset = increase != 0 && (stored < 20 || increase < 0);
                assertThat(scoreRows(c)).as(scenario).isEqualTo(offset
                        ? List.of(tuple(AdjustableValue.CONSTITUTION, ModificationType.BONUS, -increase)) : List.of());
                assertThat(calculator.derive(c).abilityScores().get(Ability.CON).value()).as(scenario).isEqualTo(stored);
                for (int picks = 1; picks <= 2; picks++) {
                    c.getPicks().add(CharacterPick.ability(c, abilities, Ability.CON));
                    assertThat(calculator.derive(c).abilityScores().get(Ability.CON).value())
                            .as("%s, %d picks", scenario, picks)
                            .isEqualTo(stored >= 20 ? stored : Math.min(20, stored + picks));
                }
            }
        }
    }

    // D13: without its row the offset increase counts again, capped at 20.
    @Test
    void deletingTheScoreRowLetsTheIncreaseCount() {
        int[][] storedAndExpected = {{16, 18}, {19, 20}};
        for (int[] row : storedAndExpected) {
            Character c = consistentCharacterWithCon(row[0]);
            species(c, "Hill Dwarf", conIncrease());
            service.apply(c, ImportedValues.fromStoredColumns(c));

            assertThat(c.getValueModifications().removeIf(m -> m.getSlot() == AdjustableValue.CONSTITUTION
                    && ImportAdjustmentService.isAdjustment(m))).isTrue();

            assertThat(calculator.derive(c).abilityScores().get(Ability.CON).value())
                    .as("stored %d", row[0]).isEqualTo(row[1]);
        }
    }

    // Stored STR 20, DEX 14, CON 19, WIS 13 under a species with STR +2, DEX -2, CON +2, WIS +1.
    private Character characterWithMixedIncreases() {
        Character c = consistentCharacter();
        c.setStrength(20);
        c.setConstitution(19);
        species(c, "Mixed Folk", feature("Ability Score Increase", 1, passive("Ability Score Increase",
                onValue(AdjustableValue.STRENGTH, flat(ModificationType.BONUS, 2)),
                onValue(AdjustableValue.DEXTERITY, flat(ModificationType.BONUS, -2)),
                onValue(AdjustableValue.CONSTITUTION, flat(ModificationType.BONUS, 2)),
                onValue(AdjustableValue.WISDOM, flat(ModificationType.BONUS, 1)))));
        return c;
    }

    private static List<org.assertj.core.groups.Tuple> scoreRows(Character c) {
        return c.getValueModifications().stream()
                .filter(ImportAdjustmentService::isAdjustment)
                .filter(m -> m.getSlot().ordinal() <= AdjustableValue.CHARISMA.ordinal())
                .map(m -> tuple(m.getSlot(), m.getType(), m.getValue()))
                .toList();
    }

    // Backfill version 2 and the full computation write the same score rows.
    @Test
    void addScoreAdjustmentsGivesTheSameScoreRowsAsApply() {
        Character applied = characterWithMixedIncreases();
        Character backfilled = characterWithMixedIncreases();

        service.apply(applied, ImportedValues.fromStoredColumns(applied));
        service.addScoreAdjustments(backfilled);

        assertThat(scoreRows(backfilled)).containsExactly(
                tuple(AdjustableValue.DEXTERITY, ModificationType.BONUS, 2),
                tuple(AdjustableValue.CONSTITUTION, ModificationType.BONUS, -2),
                tuple(AdjustableValue.WISDOM, ModificationType.BONUS, -1));
        assertThat(scoreRows(applied)).isEqualTo(scoreRows(backfilled));
        assertThat(labelRows(backfilled)).hasSize(3);
        DerivedSheet sheet = calculator.derive(backfilled);
        ImportedValues.fromStoredColumns(backfilled).abilityScores().forEach((ability, score) ->
                assertThat(sheet.abilityScores().get(ability).value()).as("score %s", ability).isEqualTo(score));
    }

    // ---- the player's own rows on a score slot (final-review ruling) --------

    private static Feature strIncrease() {
        return feature("Ability Score Increase", 1, passive("Ability Score Increase",
                onValue(AdjustableValue.STRENGTH, flat(ModificationType.BONUS, 2))));
    }

    // consistentCharacter() with stored STR 14 and the player's own row on the STR slot.
    private Character characterWithOwnStrengthRow(ModificationType type, int value) {
        Character c = consistentCharacter();
        c.setStrength(14);
        manualValueMod(c, AdjustableValue.STRENGTH, type, value).setLabel("Belt");
        return c;
    }

    // The stored score is the base; a row the player added keeps its effect:
    // the sheet shows stored + own rows, and only the increase is offset.
    @Test
    void playersOwnScoreRowKeepsItsEffect() {
        Character applied = characterWithOwnStrengthRow(ModificationType.BONUS, 2);
        species(applied, "Half-Orc", strIncrease());
        Character backfilled = characterWithOwnStrengthRow(ModificationType.BONUS, 2);
        species(backfilled, "Half-Orc", strIncrease());

        service.apply(applied, ImportedValues.fromStoredColumns(applied));
        service.addScoreAdjustments(backfilled);

        for (Character c : List.of(applied, backfilled)) {
            assertThat(scoreRows(c)).containsExactly(tuple(AdjustableValue.STRENGTH, ModificationType.BONUS, -2));
            assertThat(calculator.derive(c).abilityScores().get(Ability.STR).value()).isEqualTo(16);
            assertThat(c.getValueModifications()).filteredOn(m -> "Belt".equals(m.getLabel()))
                    .extracting(Modification::getValue).containsExactly(2);
        }
    }

    @Test
    void playersOwnScoreRowKeepsItsEffectWithoutIncreases() {
        Character applied = characterWithOwnStrengthRow(ModificationType.BONUS, 2);
        Character backfilled = characterWithOwnStrengthRow(ModificationType.BONUS, 2);

        service.apply(applied, ImportedValues.fromStoredColumns(applied));
        service.addScoreAdjustments(backfilled);

        for (Character c : List.of(applied, backfilled)) {
            assertThat(scoreRows(c)).isEmpty();
            assertThat(calculator.derive(c).abilityScores().get(Ability.STR).value()).isEqualTo(16);
        }
    }

    // The player's own OVERRIDE (or SET_BASE) decides the score: nothing is
    // corrected against it; an increase is still offset for the day it goes away.
    @Test
    void playersOwnOverrideIsLeftAlone() {
        Character plain = characterWithOwnStrengthRow(ModificationType.OVERRIDE, 19);
        Character withIncrease = characterWithOwnStrengthRow(ModificationType.OVERRIDE, 19);
        species(withIncrease, "Half-Orc", strIncrease());
        Character withSetBase = characterWithOwnStrengthRow(ModificationType.SET_BASE, 17);

        service.apply(plain, ImportedValues.fromStoredColumns(plain));
        service.apply(withIncrease, ImportedValues.fromStoredColumns(withIncrease));
        service.addScoreAdjustments(withSetBase);

        assertThat(scoreRows(plain)).isEmpty();
        assertThat(calculator.derive(plain).abilityScores().get(Ability.STR).value()).isEqualTo(19);
        assertThat(scoreRows(withIncrease)).containsExactly(
                tuple(AdjustableValue.STRENGTH, ModificationType.BONUS, -2));
        assertThat(calculator.derive(withIncrease).abilityScores().get(Ability.STR).value()).isEqualTo(19);
        assertThat(scoreRows(withSetBase)).isEmpty();
        assertThat(calculator.derive(withSetBase).abilityScores().get(Ability.STR).value()).isEqualTo(17);
    }

    // The state backfill version 2 finds: version-1 adjustments exist, then
    // the species seed gains its score increase.
    @Test
    void addScoreAdjustmentsOnlyAddsScoreRows() {
        Character c = consistentCharacter();
        c.setArmorClass(18);
        Species elf = species(c, "Elf", feature("Keen Senses", 1,
                passive("Keen Senses", onSkill(perceptionDef, flat(ModificationType.BONUS, 2)))));
        service.apply(c, ImportedValues.fromStoredColumns(c));
        CharacterValueModification acRow = c.getValueModifications().get(0);
        Modification skillRow = skillNamed(c, "Perception").getModifications().get(0);
        assertThat(labelRows(c)).containsExactlyInAnyOrder(acRow, skillRow);
        elf.getFeatures().add(conIncrease());

        service.addScoreAdjustments(c);

        assertThat(labelRows(c)).hasSize(3).contains(acRow, skillRow);
        assertThat(acRow.getSlot()).isEqualTo(AdjustableValue.ARMOR_CLASS);
        assertThat(acRow.getValue()).isEqualTo(6);
        assertThat(skillRow.getValue()).isEqualTo(-2);
        assertThat(c.getValueModifications())
                .extracting(CharacterValueModification::getSlot, Modification::getValue)
                .containsExactly(tuple(AdjustableValue.ARMOR_CLASS, 6), tuple(AdjustableValue.CONSTITUTION, -2));
        assertShowsTheImportedNumbers(c);
    }

    // A row the player deleted in the editor stays deleted.
    @Test
    void addScoreAdjustmentsDoesNotRecreateDeletedRows() {
        Character c = consistentCharacter();
        c.setArmorClass(18); // derived 12, and no adjustment row
        species(c, "Hill Dwarf", conIncrease());

        service.addScoreAdjustments(c);

        assertThat(c.getValueModifications())
                .extracting(CharacterValueModification::getSlot, Modification::getValue)
                .containsExactly(tuple(AdjustableValue.CONSTITUTION, -2));
        assertThat(labelRows(c)).hasSize(1);
        assertThat(calculator.derive(c).armorClass().value()).isEqualTo(12);
    }

    // A pick made in the editor since Part B1 moved the sheet away from the
    // stored columns on purpose: no row may pull it back.
    @Test
    void addScoreAdjustmentsKeepsPickEffects() {
        Character c = consistentCharacter();
        athleticsDef.setId(4L);
        Feature skills = pickCount(choice("Skills", 1L, 1, SelectionType.PROFICIENCY), 1, 1);
        skills.setProficiencyCategory(ProficiencyCategory.SKILL);
        c.getClasses().get(0).getLinkedClass().getFeatures().add(skills);
        c.getPicks().add(CharacterPick.skill(c, skills, athleticsDef));
        species(c, "Hill Dwarf", conIncrease());
        CharacterSkill athletics = skillNamed(c, "Athletics");
        assertThat(calculator.derive(c).skills().get(athletics).value()).isEqualTo(2); // stored column: 0

        service.addScoreAdjustments(c);

        assertThat(calculator.derive(c).skills().get(athletics).value()).isEqualTo(2);
        assertThat(athletics.getModifications()).isEmpty();
        assertThat(labelRows(c)).hasSize(1);
        assertThat(calculator.derive(c).abilityScores().get(Ability.CON).value()).isEqualTo(12);
    }

    @Test
    void addScoreAdjustmentsIsIdempotent() {
        Character c = consistentCharacter();
        species(c, "Hill Dwarf", conIncrease());
        service.addScoreAdjustments(c);
        List<Modification> first = labelRows(c);

        service.addScoreAdjustments(c);

        assertThat(first).hasSize(1);
        assertThat(labelRows(c)).containsExactlyElementsOf(first);
        assertThat(first.get(0).getValue()).isEqualTo(-2);
        assertThat(calculator.derive(c).abilityScores().get(Ability.CON).value()).isEqualTo(12);
    }

    // A score row that is already there is left alone, whatever its value.
    @Test
    void addScoreAdjustmentsLeavesAnExistingScoreRowAlone() {
        Character c = consistentCharacter();
        species(c, "Hill Dwarf", conIncrease());
        CharacterValueModification existing = manualValueMod(c, AdjustableValue.CONSTITUTION,
                ModificationType.BONUS, -1);
        existing.setLabel(ImportAdjustmentService.LABEL);

        service.addScoreAdjustments(c);

        assertThat(labelRows(c)).containsExactly(existing);
        assertThat(existing.getValue()).isEqualTo(-1);
    }

    @Test
    void retargetIfImportedMovesTheRowsAfterALinkChange() {
        Character c = consistentCharacter();
        c.setInitiative(6); // derived 2 -> +4
        service.apply(c, ImportedValues.fromStoredColumns(c));
        // A species linked after import adds +3 to initiative.
        species(c, "Alert Folk", feature("Alert", 1, passive("Alert",
                onValue(AdjustableValue.INITIATIVE, flat(ModificationType.BONUS, 3)))));
        assertThat(calculator.derive(c).initiative().value()).isEqualTo(9);

        assertThat(service.retargetIfImported(c)).isTrue();

        assertThat(c.getValueModifications()).extracting(CharacterValueModification::getSlot, Modification::getValue)
                .containsExactly(tuple(AdjustableValue.INITIATIVE, 1));
        assertThat(calculator.derive(c).initiative().value()).isEqualTo(6);
    }

    // ---- B2b F15: saves made proficient by a feat (backfill version 3) ------

    // Resilient: +1 to the picked ability and proficiency in its saving throw.
    private static CharacterFeat resilient(Character c, Ability picked) {
        Feature ability = scoreChoice("Ability", 50L, 1, 1);
        ability.setGrantsSavingThrow(true);
        CharacterFeat row = feat(c, "Resilient", ability);
        featAbilityPick(row, ability, picked);
        return row;
    }

    private static SavingThrowModification ownSaveRow(Character c, Ability ability, int value) {
        SavingThrowModification row = new SavingThrowModification();
        row.setCharacter(c);
        row.setAbility(ability);
        row.setType(ModificationType.BONUS);
        row.setOrigin(ModificationOrigin.MANUAL);
        row.setValue(value);
        row.setLabel("Ring");
        c.getSavingThrowModifications().add(row);
        return row;
    }

    @Test
    void resilientSaveKeepsItsPdfValue() {
        Character c = consistentCharacter(); // CON save 1, flag false: the PDF showed no proficiency
        resilient(c, Ability.CON);
        assertThat(calculator.derive(c).savingThrows().get(Ability.CON).value()).isEqualTo(3);

        service.retargetFeatSaves(c);

        assertThat(c.getSavingThrowModifications()).singleElement().satisfies(m -> {
            assertThat(m.getAbility()).isEqualTo(Ability.CON);
            assertThat(m.getType()).isEqualTo(ModificationType.BONUS);
            assertThat(m.getOrigin()).isEqualTo(ModificationOrigin.MANUAL);
            assertThat(m.getLabel()).isEqualTo(ImportAdjustmentService.LABEL);
            assertThat(m.getValue()).isEqualTo(-2);
            assertThat(m.getCharacter()).isSameAs(c);
        });
        assertThat(calculator.derive(c).savingThrows().get(Ability.CON).value()).isEqualTo(1);
    }

    private static SavingThrowModification adjustmentRow(Character c, Ability ability, int value) {
        SavingThrowModification row = ownSaveRow(c, ability, value);
        row.setLabel(ImportAdjustmentService.LABEL);
        return row;
    }

    @Test
    void noAdjustmentRowYetGetsOne() {
        Character c = consistentCharacter();
        resilient(c, Ability.CON);

        service.retargetFeatSaves(c);

        assertThat(c.getSavingThrowModifications()).singleElement()
                .satisfies(m -> assertThat(m.getValue()).isEqualTo(-2));
    }

    // The feat's proficiency is offset, the player's own row keeps its effect.
    @Test
    void flagFalseSaveWithAnOwnRowKeepsIt() {
        Character c = consistentCharacter(); // PDF CON save 1, PB 2, flag false
        SavingThrowModification ring = ownSaveRow(c, Ability.CON, 1);
        SavingThrowModification adjustment = adjustmentRow(c, Ability.CON, 3);
        assertThat(calculator.derive(c).savingThrows().get(Ability.CON).value()).isEqualTo(5);
        resilient(c, Ability.CON);

        service.retargetFeatSaves(c);

        assertThat(c.getSavingThrowModifications()).containsExactly(ring, adjustment);
        assertThat(adjustment.getValue()).isEqualTo(1);
        assertThat(ring.getValue()).isEqualTo(1);
        assertThat(calculator.derive(c).savingThrows().get(Ability.CON).value()).isEqualTo(5);
    }

    @Test
    void flagTrueSaveIsNotTouched() {
        Character c = consistentCharacter();
        c.setSavingThrowConstitutionProficient(true); // the PDF showed 1 + 2
        SavingThrowModification ring = ownSaveRow(c, Ability.CON, 1);
        SavingThrowModification adjustment = adjustmentRow(c, Ability.CON, 4);
        resilient(c, Ability.CON);

        service.retargetFeatSaves(c);

        assertThat(c.getSavingThrowModifications()).containsExactly(ring, adjustment);
        assertThat(ring.getValue()).isEqualTo(1);
        assertThat(adjustment.getValue()).isEqualTo(4);
    }

    @Test
    void firstClassSaveIsNotTouched() {
        Character c = consistentCharacter();
        c.getClasses().get(0).getLinkedClass().getSavingThrowProficiencies().add(Ability.CON);
        SavingThrowModification adjustment = adjustmentRow(c, Ability.CON, 4);
        resilient(c, Ability.CON);

        service.retargetFeatSaves(c);

        assertThat(c.getSavingThrowModifications()).containsExactly(adjustment);
        assertThat(adjustment.getValue()).isEqualTo(4);
    }

    @Test
    void rowThatReachesZeroIsDeleted() {
        Character c = consistentCharacter();
        adjustmentRow(c, Ability.CON, 2);
        resilient(c, Ability.CON);

        service.retargetFeatSaves(c);

        assertThat(c.getSavingThrowModifications()).isEmpty();
    }

    @Test
    void otherSavesAndValuesAreUntouched() {
        Character c = consistentCharacter();
        c.setArmorClass(18);
        c.setSavingThrowWisdom(3);
        service.apply(c, ImportedValues.fromStoredColumns(c));
        SavingThrowModification wisdomRow = c.getSavingThrowModifications().get(0);
        CharacterValueModification armorRow = c.getValueModifications().get(0);
        SavingThrowModification ring = ownSaveRow(c, Ability.CON, 1);
        resilient(c, Ability.CON);
        List<Modification> before = labelRows(c);

        service.retargetFeatSaves(c);

        assertThat(before).containsExactlyInAnyOrder(wisdomRow, armorRow);
        assertThat(labelRows(c)).hasSize(3).contains(wisdomRow, armorRow);
        assertThat(c.getSavingThrowModifications()).hasSize(3).contains(wisdomRow, ring);
        assertThat(wisdomRow.getValue()).isEqualTo(2);
        assertThat(armorRow.getValue()).isEqualTo(6);
        assertThat(ring.getValue()).isEqualTo(1);
        // Only the feat's proficiency (PB 2) is offset: PDF 1 + the player's +1.
        assertThat(c.getSavingThrowModifications()).filteredOn(m -> m.getAbility() == Ability.CON
                && ImportAdjustmentService.isAdjustment(m)).singleElement()
                .satisfies(m -> assertThat(m.getValue()).isEqualTo(-2));
        assertThat(calculator.derive(c).savingThrows().get(Ability.CON).value()).isEqualTo(2);
        assertThat(calculator.derive(c).savingThrows().get(Ability.WIS).value()).isEqualTo(3);
    }

    @Test
    void aCharacterWithoutSaveGrantingFeatsIsLeftAlone() {
        Character c = consistentCharacter();
        c.setSavingThrowWisdom(3);
        service.apply(c, ImportedValues.fromStoredColumns(c));
        SavingThrowModification wisdomRow = c.getSavingThrowModifications().get(0);

        service.retargetFeatSaves(c);

        assertThat(c.getSavingThrowModifications()).containsExactly(wisdomRow);
    }

    @Test
    void aNativeCharacterIsNeverTouched() {
        Character c = consistentCharacter();
        c.setImported(false);
        resilient(c, Ability.CON);

        service.retargetFeatSaves(c);

        assertThat(c.getSavingThrowModifications()).isEmpty();
    }

    // ---- helpers ---------------------------------------------------------

    private static CharacterSkill skillNamed(Character c, String name) {
        return c.getSkills().stream()
                .filter(s -> name.equals(s.getSkillDefinition().getName()))
                .findFirst().orElseThrow();
    }

    // Every "Imported adjustment" row on every owner.
    private static List<Modification> labelRows(Character c) {
        List<Modification> all = new ArrayList<>();
        all.addAll(c.getValueModifications());
        all.addAll(c.getSavingThrowModifications());
        c.getSkills().forEach(s -> all.addAll(s.getModifications()));
        c.getSpeeds().forEach(s -> all.addAll(s.getModifications()));
        c.getSenses().forEach(s -> all.addAll(s.getModifications()));
        return all.stream()
                .filter(m -> m.getOrigin() == ModificationOrigin.MANUAL
                        && ImportAdjustmentService.LABEL.equals(m.getLabel()))
                .toList();
    }
}
