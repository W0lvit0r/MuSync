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
    }

    @Test
    void readsAnimalHandlingFromItsMismatchedFieldNamePair() {
        Map<String, String> fields = blankStandardSkillFields();
        fields.put("Animal", "+4");
        fields.put("AnimalHandlingProf", "");

        Set<CharacterSkill> skills = importer.importSkills(fields, new Character());

        CharacterSkill animalHandling = skills.stream()
                .filter(s -> s.getSkillDefinition().getName().equals("Animal Handling")).findFirst().orElseThrow();
        assertThat(animalHandling.getModifier()).isEqualTo(4);
    }

    @Test
    void readsSleightOfHandFromItsDifferentlyCasedProfField() {
        Map<String, String> fields = blankStandardSkillFields();
        fields.put("SleightofHand", "-2");
        fields.put("SleightOfHandProf", "H");

        Set<CharacterSkill> skills = importer.importSkills(fields, new Character());

        CharacterSkill sleightOfHand = skills.stream()
                .filter(s -> s.getSkillDefinition().getName().equals("Sleight of Hand")).findFirst().orElseThrow();
        assertThat(sleightOfHand.getModifier()).isEqualTo(-2);
        assertThat(sleightOfHand.getProficiency()).isEqualTo(ProficencyLevel.HALF);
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
        assertThat(kiEnergy.getModifier()).isEqualTo(4);
        assertThat(kiEnergy.getProficiency()).isEqualTo(ProficencyLevel.HALF);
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
