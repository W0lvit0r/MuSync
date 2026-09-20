package org.wolvitor.CharacterSheet.services;

import org.junit.jupiter.api.Test;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.entities.ClassDefinition;
import org.wolvitor.CharacterSheet.entities.ClassSpellBudget;
import org.wolvitor.CharacterSheet.entities.SpellClass;
import org.wolvitor.dtos.CharacterSheet.SpellBudgetDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.CasterProgression;

import static org.assertj.core.api.Assertions.assertThat;

class SpellBudgetCalculatorTest {

    private final SpellBudgetCalculator calculator = new SpellBudgetCalculator();

    private static Class classEntry(String name, CasterProgression progression, int level, Ability ability) {
        ClassDefinition definition = new ClassDefinition();
        definition.setName(name);
        definition.setCasterProgression(progression);
        Class entry = new Class();
        entry.setClassDefinition(definition);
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

        SpellBudgetDTO result = calculator.calculate(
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

        SpellBudgetDTO result = calculator.calculate(
                paladin, classEntry("Paladin", CasterProgression.HALF, 5, Ability.CHA), budget(0, null));

        assertThat(result.getMaxSpells()).isEqualTo(5);   // 3 + floor(5/2)
    }

    // Artificer prepares INT + half level rounded UP.
    @Test
    void anArtificerPreparesOnHalfLevelRoundedUp() {
        Character artificer = new Character();
        artificer.setIntelligence(16); // +3

        SpellBudgetDTO result = calculator.calculate(
                artificer, classEntry("Artificer", CasterProgression.HALF_UP, 5, Ability.INT), budget(2, null));

        assertThat(result.getMaxSpells()).isEqualTo(6);   // 3 + ceil(5/2)
    }

    @Test
    void aPreparedCasterNeverDropsBelowOne() {
        Character cleric = new Character();
        cleric.setWisdom(6);          // -2

        SpellBudgetDTO result = calculator.calculate(
                cleric, classEntry("Cleric", CasterProgression.FULL, 1, Ability.WIS), budget(3, null));

        assertThat(result.getMaxSpells()).isEqualTo(1);
    }

    // A known caster reads a seeded table and ignores the formula entirely.
    @Test
    void aKnownCasterReadsTheSeededTable() {
        Character sorcerer = new Character();
        sorcerer.setCharisma(18);

        SpellBudgetDTO result = calculator.calculate(
                sorcerer, classEntry("Sorcerer", CasterProgression.FULL, 5, Ability.CHA), budget(5, 6));

        assertThat(result.getMaxSpells()).isEqualTo(6);
        assertThat(result.isPrepared()).isFalse();
    }

    // A homebrew class has no seeded budget row. The view must render
    // "- / -" rather than a guessed number.
    @Test
    void aHomebrewClassWithNoBudgetRowReportsUnknown() {
        SpellBudgetDTO result = calculator.calculate(
                new Character(), classEntry("Bloodbinder", CasterProgression.HALF, 5, Ability.CHA), null);

        assertThat(result.getMaxCantrips()).isNull();
        assertThat(result.getMaxSpells()).isNull();
    }

    @Test
    void aMissingAbilityScoreReportsAnUnknownSpellBudget() {
        SpellBudgetDTO result = calculator.calculate(
                new Character(), classEntry("Wizard", CasterProgression.FULL, 5, Ability.INT), budget(4, null));

        assertThat(result.getMaxSpells()).isNull();
        assertThat(result.getMaxCantrips()).isEqualTo(4);
    }
}
