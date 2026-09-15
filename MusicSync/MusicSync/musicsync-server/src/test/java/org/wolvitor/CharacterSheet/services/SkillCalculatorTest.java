package org.wolvitor.CharacterSheet.services;

import org.junit.jupiter.api.Test;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterSkill;
import org.wolvitor.Modifications.entities.SkillModification;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.ModificationType;
import org.wolvitor.enums.ProficencyLevel;

import static org.assertj.core.api.Assertions.assertThat;

class SkillCalculatorTest {

    private final SkillCalculator calculator = new SkillCalculator();

    @Test
    void withNoProficiencyReturnsJustTheAbilityModifier() {
        Character character = new Character();
        character.setDexterity(14);
        CharacterSkill skill = skill(character, Ability.DEX, ProficencyLevel.NONE);

        assertThat(calculator.calculate(skill)).isEqualTo(2);
    }

    @Test
    void fullProficiencyAddsTheWholeProficiencyBonus() {
        Character character = new Character();
        character.setDexterity(14);
        character.setProficiencyBonus(3);
        CharacterSkill skill = skill(character, Ability.DEX, ProficencyLevel.FULL);

        assertThat(calculator.calculate(skill)).isEqualTo(5);
    }

    @Test
    void expertiseDoublesTheProficiencyBonus() {
        Character character = new Character();
        character.setDexterity(14);
        character.setProficiencyBonus(3);
        CharacterSkill skill = skill(character, Ability.DEX, ProficencyLevel.EXPERTISE);

        assertThat(calculator.calculate(skill)).isEqualTo(8);
    }

    @Test
    void halfProficiencyRoundsDown() {
        Character character = new Character();
        character.setDexterity(10);
        character.setProficiencyBonus(5);
        CharacterSkill skill = skill(character, Ability.DEX, ProficencyLevel.HALF);

        assertThat(calculator.calculate(skill)).isEqualTo(2);
    }

    @Test
    void appliesAModificationOnTopOfTheProficiencyAdjustedBase() {
        Character character = new Character();
        character.setDexterity(14);
        character.setProficiencyBonus(3);
        CharacterSkill skill = skill(character, Ability.DEX, ProficencyLevel.FULL);
        SkillModification blessing = new SkillModification();
        blessing.setType(ModificationType.BONUS);
        blessing.setValue(2);
        skill.getModifications().add(blessing);

        assertThat(calculator.calculate(skill)).isEqualTo(7);
    }

    private CharacterSkill skill(Character character, Ability governingAbility, ProficencyLevel proficiency) {
        CharacterSkill skill = new CharacterSkill();
        skill.setCharacter(character);
        skill.setGoverningAbility(governingAbility);
        skill.setProficiency(proficiency);
        return skill;
    }
}
