package org.wolvitor.CharacterSheet.pdfimport;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterSkill;
import org.wolvitor.CharacterSheet.repos.SkillDefinitionRepository;
import org.wolvitor.CharacterSheet.startup.SkillDefinitionSeeder;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.ProficencyLevel;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class SkillsImporterTest {

    @Autowired
    private SkillDefinitionRepository skillDefinitionRepository;

    private SkillsImporter importer;

    @BeforeEach
    void seedSkillDefinitions() {
        new SkillDefinitionSeeder(skillDefinitionRepository).onStartup();
        importer = new SkillsImporter(skillDefinitionRepository);
    }

    private Map<String, String> blankStandardSkillFields() {
        Map<String, String> fields = new HashMap<>();
        for (String field : new String[]{
                "Acrobatics", "AcrobaticsProf", "Animal", "AnimalHandlingProf", "Arcana", "ArcanaProf",
                "Athletics", "AthleticsProf", "Deception", "DeceptionProf", "History", "HistoryProf",
                "Insight", "InsightProf", "Intimidation", "IntimidationProf", "Investigation", "InvestigationProf",
                "Medicine", "MedicineProf", "Nature", "NatureProf", "Perception", "PerceptionProf",
                "Performance", "PerformanceProf", "Persuasion", "PersuasionProf", "Religion", "ReligionProf",
                "SleightofHand", "SleightOfHandProf", "Stealth", "StealthProf", "Survival", "SurvivalProf"}) {
            fields.put(field, "");
        }
        return fields;
    }

    @Test
    void importsAllEighteenStandardSkillsEvenWhenAllBlank() {
        Set<CharacterSkill> skills = importer.importSkills(blankStandardSkillFields(), new Character());

        assertThat(skills).hasSize(18);
        assertThat(skills).allSatisfy(s -> assertThat(s.getProficiency()).isEqualTo(ProficencyLevel.NONE));
        assertThat(skills).allSatisfy(s -> assertThat(s.isDisadvantage()).isFalse());
        assertThat(skills).allSatisfy(s -> assertThat(s.getGoverningAbility()).isEqualTo(s.getSkillDefinition().getMainAbility()));
    }

    @Test
    void readsAnimalHandlingFromItsMismatchedFieldNamePairAndInfersItsGoverningAbility() {
        Map<String, String> fields = blankStandardSkillFields();
        fields.put("Animal", "+4");
        fields.put("AnimalHandlingProf", "");
        Character character = characterWithAbilities(10, 10, 10, 10, 18, 10, 2);

        Set<CharacterSkill> skills = importer.importSkills(fields, character);

        CharacterSkill animalHandling = skills.stream()
                .filter(s -> s.getSkillDefinition().getName().equals("Animal Handling")).findFirst().orElseThrow();
        assertThat(animalHandling.getGoverningAbility()).isEqualTo(Ability.WIS);
        assertThat(character.isManualReview()).isFalse();
    }

    @Test
    void readsSleightOfHandFromItsDifferentlyCasedProfFieldAndInfersItsGoverningAbility() {
        Map<String, String> fields = blankStandardSkillFields();
        fields.put("SleightofHand", "-2");
        fields.put("SleightOfHandProf", "H");
        Character character = characterWithAbilities(10, 2, 10, 10, 10, 10, 4);

        Set<CharacterSkill> skills = importer.importSkills(fields, character);

        CharacterSkill sleightOfHand = skills.stream()
                .filter(s -> s.getSkillDefinition().getName().equals("Sleight of Hand")).findFirst().orElseThrow();
        assertThat(sleightOfHand.getGoverningAbility()).isEqualTo(Ability.DEX);
        assertThat(sleightOfHand.getProficiency()).isEqualTo(ProficencyLevel.HALF);
        assertThat(character.isManualReview()).isFalse();
    }

    @Test
    void whenNoAbilitysModifierMatchesTheImpliedValueFallsBackToTheDefaultAndFlagsManualReview() {
        Map<String, String> fields = blankStandardSkillFields();
        fields.put("History", "+99");
        Character character = characterWithAbilities(10, 10, 10, 10, 10, 10, 2);

        Set<CharacterSkill> skills = importer.importSkills(fields, character);

        CharacterSkill history = skills.stream()
                .filter(s -> s.getSkillDefinition().getName().equals("History")).findFirst().orElseThrow();
        assertThat(history.getGoverningAbility()).isEqualTo(history.getSkillDefinition().getMainAbility());
        assertThat(character.isManualReview()).isTrue();
        assertThat(character.getManualReviewReason()).contains("History");
    }

    @Test
    void whenATieIncludesTheDefaultAbilityResolvesToItWithoutFlaggingManualReview() {
        Map<String, String> fields = blankStandardSkillFields();
        // History's default ability is INT; both INT and WIS are +1 here,
        // but since INT (the default) is among the tied candidates, it
        // resolves silently -- this is ordinary character math, not a
        // sign of a DM reassignment.
        fields.put("History", "+1");
        Character character = characterWithAbilities(10, 10, 10, 12, 12, 10, 2);

        Set<CharacterSkill> skills = importer.importSkills(fields, character);

        CharacterSkill history = skills.stream()
                .filter(s -> s.getSkillDefinition().getName().equals("History")).findFirst().orElseThrow();
        assertThat(history.getGoverningAbility()).isEqualTo(Ability.INT);
        assertThat(character.isManualReview()).isFalse();
    }

    @Test
    void whenATieExcludesTheDefaultAbilityFallsBackAndFlagsManualReview() {
        Map<String, String> fields = blankStandardSkillFields();
        // History's default ability is INT; STR and DEX are both +2 here
        // (a genuine tie that excludes the default), while INT itself is
        // -1 and doesn't match at all -- no signal to go on.
        fields.put("History", "+2");
        Character character = characterWithAbilities(14, 14, 10, 8, 10, 10, 2);

        Set<CharacterSkill> skills = importer.importSkills(fields, character);

        CharacterSkill history = skills.stream()
                .filter(s -> s.getSkillDefinition().getName().equals("History")).findFirst().orElseThrow();
        assertThat(history.getGoverningAbility()).isEqualTo(history.getSkillDefinition().getMainAbility());
        assertThat(character.isManualReview()).isTrue();
    }

    private Character characterWithAbilities(int str, int dex, int con, int intel, int wis, int cha, int profBonus) {
        Character character = new Character();
        character.setStrength(str);
        character.setDexterity(dex);
        character.setConstitution(con);
        character.setIntelligence(intel);
        character.setWisdom(wis);
        character.setCharisma(cha);
        character.setProficiencyBonus(profBonus);
        return character;
    }

    @Test
    void mapsEachProficiencyLetterCodeCorrectly() {
        Map<String, String> fields = blankStandardSkillFields();
        fields.put("HistoryProf", "P");
        fields.put("InsightProf", "E");
        fields.put("ArcanaProf", "H");
        fields.put("NatureProf", "");

        Set<CharacterSkill> skills = importer.importSkills(fields, new Character());

        assertThat(byName(skills, "History").getProficiency()).isEqualTo(ProficencyLevel.FULL);
        assertThat(byName(skills, "Insight").getProficiency()).isEqualTo(ProficencyLevel.EXPERTISE);
        assertThat(byName(skills, "Arcana").getProficiency()).isEqualTo(ProficencyLevel.HALF);
        assertThat(byName(skills, "Nature").getProficiency()).isEqualTo(ProficencyLevel.NONE);
    }

    @Test
    void parsesACustomSkillsNameAndAbilityOutOfItsParentheticalSuffix() {
        Map<String, String> fields = blankStandardSkillFields();
        fields.put("CustomSkill1", "Ki-Energy (WIS)");
        fields.put("CustomProf1", "H");
        fields.put("Custom Skill Bonus 1", "+4");

        Set<CharacterSkill> skills = importer.importSkills(fields, new Character());

        assertThat(skills).hasSize(19);
        CharacterSkill kiEnergy = skills.stream()
                .filter(s -> s.getSkillDefinition().getName().equals("Ki-Energy")).findFirst().orElseThrow();
        assertThat(kiEnergy.getSkillDefinition().getMainAbility()).isEqualTo(Ability.WIS);
        assertThat(kiEnergy.getSkillDefinition().getViews()).isEmpty();
        assertThat(kiEnergy.getGoverningAbility()).isEqualTo(Ability.WIS);
        assertThat(kiEnergy.getProficiency()).isEqualTo(ProficencyLevel.HALF);
    }

    @Test
    void aCustomSkillWithoutAnAbilitySuffixDefaultsToStrengthAndFlagsManualReview() {
        Map<String, String> fields = blankStandardSkillFields();
        fields.put("CustomSkill1", "Ki-Energy");
        fields.put("CustomProf1", "");
        fields.put("Custom Skill Bonus 1", "+4");
        Character character = new Character();

        Set<CharacterSkill> skills = importer.importSkills(fields, character);

        CharacterSkill kiEnergy = skills.stream()
                .filter(s -> s.getSkillDefinition().getName().equals("Ki-Energy")).findFirst().orElseThrow();
        assertThat(kiEnergy.getGoverningAbility()).isEqualTo(Ability.STR);
        assertThat(character.isManualReview()).isTrue();
        assertThat(character.getManualReviewReason()).contains("Ki-Energy");
    }

    @Test
    void emptyCustomSkillSlotsAreSkippedWithoutCreatingACharacterSkill() {
        Map<String, String> fields = blankStandardSkillFields();
        fields.put("CustomSkill1", "");
        fields.put("CustomSkill2", "");
        fields.put("CustomSkill3", "");

        Set<CharacterSkill> skills = importer.importSkills(fields, new Character());

        assertThat(skills).hasSize(18);
    }

    private CharacterSkill byName(Set<CharacterSkill> skills, String name) {
        return skills.stream()
                .filter(s -> s.getSkillDefinition().getName().equals(name))
                .findFirst()
                .orElseThrow();
    }
}
