package org.wolvitor.CharacterSheet.services;

import org.junit.jupiter.api.Test;
import org.wolvitor.CharacterSheet.derived.SheetCalculator;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.entities.ClassSpellBudget;
import org.wolvitor.CharacterSheet.entities.SpellClass;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.dtos.CharacterSheet.SpellBudgetDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.CasterProgression;
import org.wolvitor.enums.PreparedFormula;

import java.util.ArrayList;

import static org.assertj.core.api.Assertions.assertThat;

class SpellBudgetCalculatorTest {

    private final SpellBudgetCalculator calculator = new SpellBudgetCalculator();
    private final SheetCalculator sheetCalculator = new SheetCalculator();

    private SpellBudgetDTO calculate(Character character, Class entry, ClassSpellBudget row) {
        return calculator.calculate(sheetCalculator.derive(character), entry, row);
    }

    // A global class: its source key is its lower-cased name, as seeded.
    private static Class classEntry(String name, CasterProgression progression, int level, Ability ability) {
        CharacterClass global = new CharacterClass();
        global.setName(name);
        global.setSourceKey(name.toLowerCase());
        global.setCasterProgression(progression);
        return entryLinkedTo(global, level, ability);
    }

    private static Class entryLinkedTo(CharacterClass linked, int level, Ability ability) {
        Class entry = new Class();
        entry.setLinkedClass(linked);
        entry.setLevel(level);
        SpellClass spellcasting = new SpellClass();
        spellcasting.setSpellcastingAbility(ability);
        entry.getSpellcasting().add(spellcasting);
        return entry;
    }

    private static ClassSpellBudget budget(Integer cantrips, Integer spells) {
        ClassSpellBudget row = new ClassSpellBudget();
        row.setCantripsKnown(cantrips);
        row.setSpellsKnown(spells);
        return row;
    }

    // Wizard: INT modifier + wizard level.
    @Test
    void aPreparedCasterUsesTheAbilityPlusLevelFormula() {
        Character wizard = new Character();
        wizard.setIntelligence(18);   // +4

        SpellBudgetDTO result = calculate(
                wizard, classEntry("Wizard", CasterProgression.FULL, 5, Ability.INT), budget(4, null));

        assertThat(result.getMaxSpells()).isEqualTo(9);
        assertThat(result.getMaxCantrips()).isEqualTo(4);
        assertThat(result.isPrepared()).isTrue();
    }

    // Paladin prepares CHA + HALF paladin level rounded DOWN. Note this is
    // deliberately not the same rounding the slot calculator uses for a
    // single-class paladin -- two different rules for two different
    // quantities.
    @Test
    void aPaladinPreparesOnHalfLevelRoundedDown() {
        Character paladin = new Character();
        paladin.setCharisma(16);      // +3

        SpellBudgetDTO result = calculate(
                paladin, classEntry("Paladin", CasterProgression.HALF, 5, Ability.CHA), budget(0, null));

        assertThat(result.getMaxSpells()).isEqualTo(5);   // 3 + floor(5/2)
    }

    // Artificer prepares INT + half level rounded UP.
    @Test
    void anArtificerPreparesOnHalfLevelRoundedUp() {
        Character artificer = new Character();
        artificer.setIntelligence(16); // +3

        SpellBudgetDTO result = calculate(
                artificer, classEntry("Artificer", CasterProgression.HALF_UP, 5, Ability.INT), budget(2, null));

        assertThat(result.getMaxSpells()).isEqualTo(6);   // 3 + ceil(5/2)
    }

    @Test
    void aPreparedCasterNeverDropsBelowOne() {
        Character cleric = new Character();
        cleric.setWisdom(6);          // -2

        SpellBudgetDTO result = calculate(
                cleric, classEntry("Cleric", CasterProgression.FULL, 1, Ability.WIS), budget(3, null));

        assertThat(result.getMaxSpells()).isEqualTo(1);
    }

    // A known caster reads a seeded table and ignores the formula entirely.
    @Test
    void aKnownCasterReadsTheSeededTable() {
        Character sorcerer = new Character();
        sorcerer.setCharisma(18);

        SpellBudgetDTO result = calculate(
                sorcerer, classEntry("Sorcerer", CasterProgression.FULL, 5, Ability.CHA), budget(5, 6));

        assertThat(result.getMaxSpells()).isEqualTo(6);
        assertThat(result.isPrepared()).isFalse();
    }

    // "Cleric (Homebrew)" replacing the global Cleric follows the Cleric's
    // rules (rulesKey), so it prepares on the formula like a Cleric.
    @Test
    void aHomebrewClassReplacingClericIsAPreparedCaster() {
        CharacterClass globalCleric = new CharacterClass(1L, null, "Cleric", new ArrayList<>());
        globalCleric.setSourceKey("cleric");
        CharacterClass replacement = new CharacterClass(2L, 7L, "Cleric (Homebrew)", new ArrayList<>());
        replacement.setCasterProgression(CasterProgression.FULL);
        replacement.setReplacesClass(globalCleric);
        Character cleric = new Character();
        cleric.setWisdom(16);         // +3

        SpellBudgetDTO result = calculate(
                cleric, entryLinkedTo(replacement, 4, Ability.WIS), budget(4, null));

        assertThat(result.isPrepared()).isTrue();
        assertThat(result.getMaxSpells()).isEqualTo(7);   // 3 + 4
    }

    // A fully custom homebrew class has no rules key, so it is never a
    // prepared caster -- even one named like an SRD caster.
    @Test
    void aCustomHomebrewClassIsNotAPreparedCaster() {
        CharacterClass custom = new CharacterClass(3L, 7L, "Wizard", new ArrayList<>());
        custom.setCasterProgression(CasterProgression.FULL);
        Character wizard = new Character();
        wizard.setIntelligence(18);

        SpellBudgetDTO result = calculate(
                wizard, entryLinkedTo(custom, 5, Ability.INT), budget(4, 6));

        assertThat(result.isPrepared()).isFalse();
        assertThat(result.getMaxSpells()).isEqualTo(6);
    }

    // A homebrew class with no budget row. The view must render "- / -"
    // rather than a guessed number.
    @Test
    void aHomebrewClassWithNoBudgetRowReportsUnknown() {
        CharacterClass homebrew = new CharacterClass(4L, 7L, "Bloodbinder", new ArrayList<>());
        homebrew.setCasterProgression(CasterProgression.HALF);
        SpellBudgetDTO result = calculate(
                new Character(), entryLinkedTo(homebrew, 5, Ability.CHA), null);

        assertThat(result.getMaxCantrips()).isNull();
        assertThat(result.getMaxSpells()).isNull();
    }

    @Test
    void aMissingAbilityScoreReportsAnUnknownSpellBudget() {
        SpellBudgetDTO result = calculate(
                new Character(), classEntry("Wizard", CasterProgression.FULL, 5, Ability.INT), budget(4, null));

        assertThat(result.getMaxSpells()).isNull();
        assertThat(result.getMaxCantrips()).isEqualTo(4);
    }

    // A native Wizard has no SpellClass row: the ability comes from the class.
    @Test
    void preparedBudgetUsesTheClassAbility() {
        CharacterClass wizardClass = new CharacterClass();
        wizardClass.setName("Wizard");
        wizardClass.setSourceKey("wizard");
        wizardClass.setCasterProgression(CasterProgression.FULL);
        wizardClass.setSpellcastingAbility(Ability.INT);
        Class entry = new Class();
        entry.setLinkedClass(wizardClass);
        entry.setLevel(3);
        Character wizard = new Character();
        wizard.setIntelligence(16);   // +3

        SpellBudgetDTO result = calculate(wizard, entry, budget(3, null));

        assertThat(result.getMaxSpells()).isEqualTo(6);   // max(1, 3 + 3)
        assertThat(result.isPrepared()).isTrue();
    }

    // The catalogue and calculate share one rule: a replacing class follows
    // the SRD class it replaces.
    @Test
    void formulaOfFollowsTheReplacedClass() {
        assertThat(SpellBudgetCalculator.formulaOf(srdClass("cleric"))).isEqualTo(PreparedFormula.LEVEL);
        assertThat(SpellBudgetCalculator.formulaOf(srdClass("druid"))).isEqualTo(PreparedFormula.LEVEL);
        assertThat(SpellBudgetCalculator.formulaOf(srdClass("wizard"))).isEqualTo(PreparedFormula.LEVEL);
        assertThat(SpellBudgetCalculator.formulaOf(srdClass("paladin"))).isEqualTo(PreparedFormula.HALF_DOWN);
        assertThat(SpellBudgetCalculator.formulaOf(srdClass("artificer"))).isEqualTo(PreparedFormula.HALF_UP);
        assertThat(SpellBudgetCalculator.formulaOf(srdClass("bard"))).isEqualTo(PreparedFormula.NONE);

        CharacterClass homebrew = new CharacterClass();
        homebrew.setName("Cleric (Homebrew)");
        homebrew.setReplacesClass(srdClass("cleric"));
        assertThat(SpellBudgetCalculator.formulaOf(homebrew)).isEqualTo(PreparedFormula.LEVEL);

        CharacterClass custom = new CharacterClass();
        custom.setName("Witch");
        assertThat(SpellBudgetCalculator.formulaOf(custom)).isEqualTo(PreparedFormula.NONE);
        assertThat(SpellBudgetCalculator.formulaOf(null)).isEqualTo(PreparedFormula.NONE);
    }

    private static CharacterClass srdClass(String key) {
        CharacterClass cls = new CharacterClass();
        cls.setName(key);
        cls.setSourceKey(key);
        return cls;
    }
}
