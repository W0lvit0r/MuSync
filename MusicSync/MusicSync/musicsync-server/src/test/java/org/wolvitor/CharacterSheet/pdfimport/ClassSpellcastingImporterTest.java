package org.wolvitor.CharacterSheet.pdfimport;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Classes.repos.SubclassRepository;
import org.wolvitor.Classes.services.SubclassCatalog;
import org.wolvitor.Classes.startup.GlobalClassSeeder;
import org.wolvitor.Classes.startup.SubclassSelectionSeeder;
import org.wolvitor.enums.Ability;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class ClassSpellcastingImporterTest {

    @Autowired
    private CharacterClassRepository characterClassRepository;
    @Autowired
    private SubclassRepository subclassRepository;
    @Autowired
    private org.wolvitor.CharacterSheet.repos.CharacterClassEntryRepository characterClassEntryRepository;

    private ClassSpellcastingImporter importer;

    @BeforeEach
    void seedGlobalClasses() {
        new GlobalClassSeeder(characterClassRepository).onStartup();
        new SubclassSelectionSeeder(characterClassRepository).onStartup();
        importer = new ClassSpellcastingImporter(characterClassRepository, new SubclassCatalog(subclassRepository, characterClassRepository, characterClassEntryRepository));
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
        Class cleric = classes.stream().filter(c -> c.getLinkedClass().getName().equals("Cleric")).findFirst().orElseThrow();
        assertThat(cleric.getLevel()).isEqualTo(5);
        assertThat(cleric.getSpellcasting()).hasSize(1);
        assertThat(cleric.getSpellcasting().get(0).getSpellcastingAbility()).isEqualTo(Ability.WIS);
        assertThat(cleric.getSpellcasting().get(0).getSpellSaveDC()).isEqualTo(16);
        assertThat(cleric.getSpellcasting().get(0).getSpellAttackBonus()).isEqualTo(8);

        Class warlock = classes.stream().filter(c -> c.getLinkedClass().getName().equals("Warlock")).findFirst().orElseThrow();
        assertThat(warlock.getLevel()).isEqualTo(5);
        assertThat(warlock.getSpellcasting()).hasSize(1);
        assertThat(warlock.getSpellcasting().get(0).getSpellcastingAbility()).isEqualTo(Ability.CHA);

        assertThat(character.isManualReview()).isFalse();
    }

    // D8: the first class on the PDF's "CLASS  LEVEL" line is the character's first class.
    @Test
    void theFirstParsedClassIsTheFirstClass() {
        Map<String, String> fields = new HashMap<>();
        fields.put("CLASS  LEVEL", "Cleric 5 / Warlock 3");
        Character character = new Character();

        List<Class> classes = importer.importClasses(fields, character);

        assertThat(classes).extracting(Class::getName).containsExactly("Cleric", "Warlock");
        assertThat(classes.get(0).isFirstClass()).isTrue();
        assertThat(classes.get(1).isFirstClass()).isFalse();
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
        assertThat(classes.get(0).getLinkedClass().getName()).isEqualTo("Barbarian");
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
        assertThat(wizard.getLinkedClass().getName()).isEqualTo("Wizard");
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
    void mismatchedSpellcastingTokenCountsAppendsToAnExistingManualReviewNoteInsteadOfOverwritingIt() {
        Map<String, String> fields = new HashMap<>();
        fields.put("CLASS  LEVEL", "Cleric 5 / Warlock 5");
        fields.put("spellCastingClass0", "Cleric / Warlock");
        fields.put("spellCastingAbility0", "WIS");
        fields.put("spellSaveDC0", "16 / 16");
        fields.put("spellAtkBonus0", "+8 / +8");
        Character character = new Character();
        ManualReviewNotes.flag(character, "Species 'X' not found");

        importer.importClasses(fields, character);

        assertThat(character.isManualReview()).isTrue();
        assertThat(character.getManualReviewReason()).startsWith("Species 'X' not found; ");
        assertThat(character.getManualReviewReason()).contains("Spellcasting header fields have mismatched token counts");
    }

    @Test
    void anUnmatchedHomebrewClassNameStillCreatesAClassEntryWithNoClassLink() {
        Map<String, String> fields = new HashMap<>();
        fields.put("CLASS  LEVEL", "HomebrewClass 3");
        Character character = new Character();

        List<Class> classes = importer.importClasses(fields, character);

        assertThat(classes).hasSize(1);
        assertThat(classes.get(0).getLinkedClass()).isNull();
        assertThat(classes.get(0).getLevel()).isEqualTo(3);
    }

    @Test
    void aBlankClassLevelFieldImportsNoClassesWithoutFailing() {
        Character character = new Character();

        List<Class> classes = importer.importClasses(new HashMap<>(), character);

        assertThat(classes).isEmpty();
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

    // --- D8 resolution ---------------------------------------------------

    @Test
    void aCustomHomebrewNameLinksTheCampaignsHomebrewClass() {
        CharacterClass bloodHunter = characterClassRepository.save(new CharacterClass(null, 1L, "Blood Hunter", new ArrayList<>()));

        List<Class> classes = importer.importClasses(classLevel("blood hunter 5"), characterIn(1L));

        assertThat(classes).hasSize(1);
        assertThat(classes.get(0).getLinkedClass()).isEqualTo(bloodHunter);
        assertThat(classes.get(0).getName()).isEqualTo("blood hunter");
    }

    @Test
    void aGlobalNameLinksTheGlobalClass() {
        List<Class> classes = importer.importClasses(classLevel("Cleric 5"), characterIn(1L));

        assertThat(classes.get(0).getLinkedClass().getSourceKey()).isEqualTo("cleric");
        assertThat(classes.get(0).getLinkedClass().isGlobal()).isTrue();
    }

    @Test
    void aGlobalNameLinksTheHomebrewClassThatReplacesItInThisCampaign() {
        CharacterClass replacement = replacementOfClericIn(1L);

        List<Class> classes = importer.importClasses(classLevel("Cleric 5"), characterIn(1L));

        assertThat(classes.get(0).getLinkedClass()).isEqualTo(replacement);
        // D4: the imported name is kept for provenance.
        assertThat(classes.get(0).getName()).isEqualTo("Cleric");
    }

    @Test
    void aReplacementInAnotherCampaignDoesNotApplyHere() {
        replacementOfClericIn(2L);

        List<Class> classes = importer.importClasses(classLevel("Cleric 5"), characterIn(1L));

        assertThat(classes.get(0).getLinkedClass().getSourceKey()).isEqualTo("cleric");
    }

    @Test
    void doesNotLinkAHomebrewClassOfTheSameNameFromAnotherCampaign() {
        characterClassRepository.save(new CharacterClass(null, 2L, "Blood Hunter", new ArrayList<>()));

        List<Class> classes = importer.importClasses(classLevel("Blood Hunter 5"), characterIn(1L));

        assertThat(classes.get(0).getLinkedClass()).isNull();
        assertThat(classes.get(0).getName()).isEqualTo("Blood Hunter");
        assertThat(classes.get(0).getLevel()).isEqualTo(5);
    }

    @Test
    void anUnknownNameStaysUnlinkedWithItsNameKept() {
        List<Class> classes = importer.importClasses(classLevel("Bloodhunter 5"), characterIn(1L));

        assertThat(classes).hasSize(1);
        assertThat(classes.get(0).getLinkedClass()).isNull();
        assertThat(classes.get(0).getName()).isEqualTo("Bloodhunter");
        assertThat(character(classes).isManualReview()).isFalse();
    }

    @Test
    void aCharacterWithoutCampaignLinksOnlyGlobals() {
        characterClassRepository.save(new CharacterClass(null, 1L, "Blood Hunter", new ArrayList<>()));

        List<Class> classes = importer.importClasses(classLevel("Blood Hunter 3 / Wizard 2"), new Character());

        assertThat(classes.get(0).getLinkedClass()).isNull();
        assertThat(classes.get(1).getLinkedClass().getSourceKey()).isEqualTo("wizard");
    }

    // --- D16 subclass import ------------------------------------------

    private static final String GORDON_LIKE = String.join("\n",
            "=== CLERIC FEATURES ===",
            "* Spellcasting · PHB 58 You can cast prepared cleric spells.",
            "* Divine Domain · PHB 58 You choose a divine domain.",
            "| Life Domain (Nox)",
            "* Divine Order (Nox) · You have dedicated yourself.",
            "| Protector · Trained for battle.",
            "=== WARLOCK FEATURES ===",
            "* Otherworldly Patron · PHB 107 You have struck a bargain.",
            "| The Undead",
            "=== LIGHTFOOT HALFLING SPECIES TRAITS ===",
            "* Lucky · BR 28");

    @Test
    void anUnmatchedSubclassNameFlagsTheCharacterForManualReviewPerEntry() {
        Map<String, String> fields = classLevel("Cleric 5 / Warlock 5");
        fields.put("FeaturesTraits1", GORDON_LIKE);
        Character character = characterIn(1L);

        List<Class> classes = importer.importClasses(fields, character);

        Class cleric = classes.stream().filter(c -> "Cleric".equals(c.getLinkedClass().getName())).findFirst().orElseThrow();
        assertThat(cleric.getSubclassName()).isEqualTo("Life Domain (Nox)");
        assertThat(cleric.getLinkedSubclass()).isNull();

        Class warlock = classes.stream().filter(c -> "Warlock".equals(c.getLinkedClass().getName())).findFirst().orElseThrow();
        assertThat(warlock.getSubclassName()).isEqualTo("The Undead");
        assertThat(warlock.getLinkedSubclass()).isNull();

        assertThat(character.isManualReview()).isTrue();
        assertThat(character.getManualReviewReason())
                .contains("Subclass 'Life Domain (Nox)' not found for Cleric")
                .contains("Subclass 'The Undead' not found for Warlock");
    }

    @Test
    void aMatchingSubclassNameLinksItAndDropsItsOwnNoteFromTheReason() {
        CharacterClass clericGlobal = characterClassRepository.findBySourceKey("cleric").orElseThrow();
        Subclass lifeDomainNox = subclassRepository.save(new Subclass(null, clericGlobal, 1L, "Life Domain (Nox)"));

        Map<String, String> fields = classLevel("Cleric 5 / Warlock 5");
        fields.put("FeaturesTraits1", GORDON_LIKE);
        Character character = characterIn(1L);

        List<Class> classes = importer.importClasses(fields, character);

        Class cleric = classes.stream().filter(c -> "Cleric".equals(c.getLinkedClass().getName())).findFirst().orElseThrow();
        assertThat(cleric.getSubclassName()).isEqualTo("Life Domain (Nox)");
        assertThat(cleric.getLinkedSubclass()).isEqualTo(lifeDomainNox);

        // [mutate: skip the findByName link] -- breaking the link call
        // would leave the Cleric note in the reason.
        assertThat(character.getManualReviewReason()).doesNotContain("not found for Cleric");
        assertThat(character.getManualReviewReason()).contains("Subclass 'The Undead' not found for Warlock");
    }

    @Test
    void aSimilarButNotIdenticalSubclassNameDoesNotLink() {
        CharacterClass clericGlobal = characterClassRepository.findBySourceKey("cleric").orElseThrow();
        // D10: no normalisation beyond case/trim -- "Life Domain (Nox)" is
        // not the same name as "Life Domain".
        subclassRepository.save(new Subclass(null, clericGlobal, null, "Life Domain"));

        Map<String, String> fields = classLevel("Cleric 5 / Warlock 5");
        fields.put("FeaturesTraits1", GORDON_LIKE);
        Character character = characterIn(1L);

        List<Class> classes = importer.importClasses(fields, character);

        Class cleric = classes.stream().filter(c -> "Cleric".equals(c.getLinkedClass().getName())).findFirst().orElseThrow();
        // [mutate: normalise away parentheses] -- if ClassNames.normalize
        // ever stripped parentheses, this would wrongly match "Life Domain".
        assertThat(cleric.getSubclassName()).isEqualTo("Life Domain (Nox)");
        assertThat(cleric.getLinkedSubclass()).isNull();
        assertThat(character.getManualReviewReason()).contains("Subclass 'Life Domain (Nox)' not found for Cleric");
    }

    @Test
    void noFeaturesTraitsFieldsMeansNoSubclassNameAndNoNote() {
        Map<String, String> fields = classLevel("Cleric 5 / Warlock 5");
        Character character = characterIn(1L);

        List<Class> classes = importer.importClasses(fields, character);

        assertThat(classes).allSatisfy(c -> {
            assertThat(c.getSubclassName()).isNull();
            assertThat(c.getLinkedSubclass()).isNull();
        });
        assertThat(character.isManualReview()).isFalse();
    }

    private CharacterClass replacementOfClericIn(Long campaignId) {
        CharacterClass homebrew = new CharacterClass(null, campaignId, "Cleric (Homebrew)", new ArrayList<>());
        homebrew.setReplacesClass(characterClassRepository.findBySourceKey("cleric").orElseThrow());
        return characterClassRepository.save(homebrew);
    }

    private static Map<String, String> classLevel(String value) {
        Map<String, String> fields = new HashMap<>();
        fields.put("CLASS  LEVEL", value);
        return fields;
    }

    private static Character characterIn(Long campaignId) {
        Character character = new Character();
        character.setCampaignId(campaignId);
        return character;
    }

    private static Character character(List<Class> classes) {
        return classes.get(0).getCharacter();
    }
}
