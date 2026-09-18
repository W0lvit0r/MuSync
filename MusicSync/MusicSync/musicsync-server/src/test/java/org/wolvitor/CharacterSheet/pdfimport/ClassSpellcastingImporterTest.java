package org.wolvitor.CharacterSheet.pdfimport;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.repos.ClassDefinitionRepository;
import org.wolvitor.CharacterSheet.startup.ClassDefinitionSeeder;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.enums.Ability;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class ClassSpellcastingImporterTest {

    @Autowired
    private ClassDefinitionRepository classDefinitionRepository;
    @Autowired
    private CharacterClassRepository characterClassRepository;

    private ClassSpellcastingImporter importer;

    @BeforeEach
    void seedClassDefinitions() {
        new ClassDefinitionSeeder(classDefinitionRepository).onStartup();
        importer = new ClassSpellcastingImporter(classDefinitionRepository, characterClassRepository);
    }

    @Test
    void splitsAMulticlassCharacterIntoOneClassEntryPerClassWithSpellcastingAttachedToEach() {
        Map<String, String> fields = new HashMap<>();
        fields.put("CLASS  LEVEL", "Cleric 5 / Warlock 5");
        fields.put("spellCastingClass0", "Cleric / Warlock");
        fields.put("spellCastingAbility0", "WIS / CHA");
        fields.put("spellSaveDC0", "16 / 16");
        fields.put("spellAtkBonus0", "+8 / +8");
        Character character = new Character();

        List<Class> classes = importer.importClasses(fields, character);

        assertThat(classes).hasSize(2);
        Class cleric = classes.stream().filter(c -> c.getClassDefinition().getName().equals("Cleric")).findFirst().orElseThrow();
        assertThat(cleric.getLevel()).isEqualTo(5);
        assertThat(cleric.getSpellcasting()).hasSize(1);
        assertThat(cleric.getSpellcasting().get(0).getSpellcastingAbility()).isEqualTo(Ability.WIS);
        assertThat(cleric.getSpellcasting().get(0).getSpellSaveDC()).isEqualTo(16);
        assertThat(cleric.getSpellcasting().get(0).getSpellAttackBonus()).isEqualTo(8);

        Class warlock = classes.stream().filter(c -> c.getClassDefinition().getName().equals("Warlock")).findFirst().orElseThrow();
        assertThat(warlock.getLevel()).isEqualTo(5);
        assertThat(warlock.getSpellcasting()).hasSize(1);
        assertThat(warlock.getSpellcasting().get(0).getSpellcastingAbility()).isEqualTo(Ability.CHA);

        assertThat(character.isManualReview()).isFalse();
    }

    @Test
    void aSingleClassNonMulticlassNonCasterCharacterImportsCorrectlyWithNoSpellClasses() {
        Map<String, String> fields = new HashMap<>();
        fields.put("CLASS  LEVEL", "Barbarian 1");
        fields.put("spellCastingClass0", "");
        fields.put("spellCastingAbility0", "");
        fields.put("spellSaveDC0", "");
        fields.put("spellAtkBonus0", "");
        Character character = new Character();

        List<Class> classes = importer.importClasses(fields, character);

        assertThat(classes).hasSize(1);
        assertThat(classes.get(0).getClassDefinition().getName()).isEqualTo("Barbarian");
        assertThat(classes.get(0).getLevel()).isEqualTo(1);
        assertThat(classes.get(0).getSpellcasting()).isEmpty();
        assertThat(character.isManualReview()).isFalse();
    }

    @Test
    void aSingleClassCasterImportsItsOneSpellClass() {
        Map<String, String> fields = new HashMap<>();
        fields.put("CLASS  LEVEL", "Wizard 5");
        fields.put("spellCastingClass0", "Wizard");
        fields.put("spellCastingAbility0", "INT");
        fields.put("spellSaveDC0", "14");
        fields.put("spellAtkBonus0", "+6");
        Character character = new Character();

        List<Class> classes = importer.importClasses(fields, character);

        assertThat(classes).hasSize(1);
        Class wizard = classes.get(0);
        assertThat(wizard.getClassDefinition().getName()).isEqualTo("Wizard");
        assertThat(wizard.getSpellcasting()).hasSize(1);
        assertThat(wizard.getSpellcasting().get(0).getSpellcastingAbility()).isEqualTo(Ability.INT);
        assertThat(wizard.getSpellcasting().get(0).getSpellSaveDC()).isEqualTo(14);
        assertThat(wizard.getSpellcasting().get(0).getSpellAttackBonus()).isEqualTo(6);
        assertThat(character.isManualReview()).isFalse();
    }

    @Test
    void mismatchedSpellcastingTokenCountsFlagsTheCharacterForManualReviewInsteadOfGuessing() {
        Map<String, String> fields = new HashMap<>();
        fields.put("CLASS  LEVEL", "Cleric 5 / Warlock 5");
        fields.put("spellCastingClass0", "Cleric / Warlock");
        fields.put("spellCastingAbility0", "WIS");
        fields.put("spellSaveDC0", "16 / 16");
        fields.put("spellAtkBonus0", "+8 / +8");
        Character character = new Character();

        List<Class> classes = importer.importClasses(fields, character);

        assertThat(classes).hasSize(2);
        assertThat(classes).allSatisfy(c -> assertThat(c.getSpellcasting()).isEmpty());
        assertThat(character.isManualReview()).isTrue();
        assertThat(character.getManualReviewReason()).contains("spellCastingAbility0=1");
    }

    @Test
    void anUnmatchedHomebrewClassNameStillCreatesAClassEntryWithNoDefinitionLink() {
        Map<String, String> fields = new HashMap<>();
        fields.put("CLASS  LEVEL", "HomebrewClass 3");
        Character character = new Character();

        List<Class> classes = importer.importClasses(fields, character);

        assertThat(classes).hasSize(1);
        assertThat(classes.get(0).getClassDefinition()).isNull();
        assertThat(classes.get(0).getLevel()).isEqualTo(3);
    }

    @Test
    void aBlankClassLevelFieldImportsNoClassesWithoutFailing() {
        Character character = new Character();

        List<Class> classes = importer.importClasses(new HashMap<>(), character);

        assertThat(classes).isEmpty();
    }

    @Test
    void theParsedNameIsStoredEvenWhenNoDefinitionMatches() {
        Map<String, String> fields = new HashMap<>();
        fields.put("CLASS  LEVEL", "Bloodhunter 5");
        Character character = new Character();

        List<Class> classes = importer.importClasses(fields, character);

        assertThat(classes).hasSize(1);
        assertThat(classes.get(0).getName()).isEqualTo("Bloodhunter");
        assertThat(classes.get(0).getClassDefinition()).isNull();
        // Pins the real behaviour, not an assumed one: character has no
        // campaignId here, and Spring Data JPA translates a null argument on
        // a derived query into "IS NULL", not a guaranteed no-match -- so a
        // null campaignId would match `classes` rows that also have a null
        // campaign_id. No such rows exist today (campaignId is required to
        // create a class), so this is inert, but it must stay null on
        // purpose rather than by accident.
        assertThat(classes.get(0).getCampaignClass()).isNull();
    }

    @Test
    void aPathologicallyLongParsedNameIsTruncatedToTheColumnLimitInsteadOfFailingTheImport() {
        String oversizedName = "A".repeat(200);
        Map<String, String> fields = new HashMap<>();
        fields.put("CLASS  LEVEL", oversizedName + " 5");
        Character character = new Character();

        List<Class> classes = importer.importClasses(fields, character);

        assertThat(classes).hasSize(1);
        assertThat(classes.get(0).getName()).hasSize(120);
        assertThat(classes.get(0).getName()).isEqualTo("A".repeat(120));
        assertThat(classes.get(0).getLevel()).isEqualTo(5);
    }

    @Test
    void theCampaignClassIsLinkedWhenOneMatchesByName() {
        CharacterClass campaignClass = new CharacterClass();
        campaignClass.setCampaignId(1L);
        campaignClass.setName("barbarian");
        characterClassRepository.save(campaignClass);

        Map<String, String> fields = new HashMap<>();
        fields.put("CLASS  LEVEL", "Barbarian 5");
        Character character = new Character();
        character.setCampaignId(1L);

        List<Class> classes = importer.importClasses(fields, character);

        assertThat(classes).hasSize(1);
        assertThat(classes.get(0).getCampaignClass()).isEqualTo(campaignClass);
        assertThat(character.isManualReview()).isFalse();
    }

    @Test
    void doesNotLinkACampaignClassOfTheSameNameFromAnotherCampaign() {
        CharacterClass classInAnotherCampaign = new CharacterClass();
        classInAnotherCampaign.setCampaignId(2L);
        classInAnotherCampaign.setName("Barbarian");
        characterClassRepository.save(classInAnotherCampaign);

        Map<String, String> fields = new HashMap<>();
        fields.put("CLASS  LEVEL", "Barbarian 5");
        Character character = new Character();
        character.setCampaignId(1L);

        List<Class> classes = importer.importClasses(fields, character);

        assertThat(classes).hasSize(1);
        assertThat(classes.get(0).getCampaignClass()).isNull();
        assertThat(character.isManualReview()).isFalse();
    }

    @Test
    void theLinkStaysNullWhenNoCampaignClassMatches() {
        Map<String, String> fields = new HashMap<>();
        fields.put("CLASS  LEVEL", "Barbarian 5");
        Character character = new Character();
        character.setCampaignId(1L);

        List<Class> classes = importer.importClasses(fields, character);

        assertThat(classes).hasSize(1);
        assertThat(classes.get(0).getCampaignClass()).isNull();
        assertThat(character.isManualReview()).isFalse();
    }

    @Test
    void multipleMatchesLinkNeitherAndFlagManualReview() {
        CharacterClass first = new CharacterClass();
        first.setCampaignId(1L);
        first.setName("Barbarian");
        characterClassRepository.save(first);
        CharacterClass second = new CharacterClass();
        second.setCampaignId(1L);
        second.setName("Barbarian");
        characterClassRepository.save(second);

        Map<String, String> fields = new HashMap<>();
        fields.put("CLASS  LEVEL", "Barbarian 5");
        Character character = new Character();
        character.setCampaignId(1L);

        List<Class> classes = importer.importClasses(fields, character);

        assertThat(classes).hasSize(1);
        assertThat(classes.get(0).getCampaignClass()).isNull();
        assertThat(character.isManualReview()).isTrue();
        assertThat(character.getManualReviewReason()).contains("Barbarian");
    }
}
