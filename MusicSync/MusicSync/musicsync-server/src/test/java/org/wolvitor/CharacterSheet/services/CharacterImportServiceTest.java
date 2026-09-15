package org.wolvitor.CharacterSheet.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.mock.web.MockMultipartFile;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.SenseEntry;
import org.wolvitor.CharacterSheet.entities.SpeedEntry;
import org.wolvitor.CharacterSheet.pdfimport.BattleDefensesImporter;
import org.wolvitor.CharacterSheet.pdfimport.ClassSpellcastingImporter;
import org.wolvitor.CharacterSheet.pdfimport.IdentityAbilitiesImporter;
import org.wolvitor.CharacterSheet.pdfimport.InventoryProficienciesImporter;
import org.wolvitor.CharacterSheet.pdfimport.SkillsImporter;
import org.wolvitor.CharacterSheet.repos.CharacterRepository;
import org.wolvitor.CharacterSheet.repos.ClassDefinitionRepository;
import org.wolvitor.CharacterSheet.repos.SkillDefinitionRepository;
import org.wolvitor.CharacterSheet.startup.ClassDefinitionSeeder;
import org.wolvitor.CharacterSheet.startup.SkillDefinitionSeeder;
import org.wolvitor.enums.SenseType;
import org.wolvitor.enums.SizeEnum;
import org.wolvitor.enums.SpeedType;

import java.io.IOException;
import java.io.InputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

@DataJpaTest
class CharacterImportServiceTest {

    @Autowired
    private CharacterRepository characterRepository;
    @Autowired
    private ClassDefinitionRepository classDefinitionRepository;
    @Autowired
    private SkillDefinitionRepository skillDefinitionRepository;

    private CharacterImportService importService;

    @BeforeEach
    void setUp() {
        new ClassDefinitionSeeder(classDefinitionRepository).onStartup();
        new SkillDefinitionSeeder(skillDefinitionRepository).onStartup();
        importService = new CharacterImportService(
                characterRepository,
                new IdentityAbilitiesImporter(),
                new ClassSpellcastingImporter(classDefinitionRepository),
                new SkillsImporter(skillDefinitionRepository),
                new BattleDefensesImporter(),
                new InventoryProficienciesImporter());
    }

    private MockMultipartFile sampleFile(String filename) throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/character-sheets/" + filename)) {
            return new MockMultipartFile("file", filename, "application/pdf", in.readAllBytes());
        }
    }

    @Test
    void importsGordonTumbleweedsMulticlassCharacter() throws IOException {
        Character character = importService.importFromPdf(sampleFile("GordonTumbleweed.pdf"), 1L, 5L);

        assertThat(character.getId()).isNotNull();
        assertThat(character.getCampaignId()).isEqualTo(1L);
        assertThat(character.getOwnerId()).isEqualTo(5L);
        assertThat(character.getName()).isEqualTo("Gordon Tumbleweed");
        assertThat(character.getSpecies()).isEqualTo("Lightfoot Halfling");
        assertThat(character.getMaxHp()).isEqualTo(83);
        assertThat(character.getTempHp()).isZero();
        assertThat(character.isManualReview()).isFalse();
        assertThat(character.getClasses()).hasSize(2);
        assertThat(character.getClasses().stream().mapToInt(c -> c.getSpellcasting().size()).sum()).isEqualTo(2);
        assertThat(character.getSkills()).hasSize(18);
        assertThat(character.getSpeeds()).extracting(SpeedEntry::getType, SpeedEntry::getBaseValue)
                .containsExactlyInAnyOrder(
                        tuple(SpeedType.WALKING, 45),
                        tuple(SpeedType.SWIMMING, 70));
        assertThat(character.getDefenses()).hasSize(1);
        assertThat(character.getItems()).contains("Bag of Holding");
        assertThat(character.getAttunedItems()).contains("Molaesmyrian Weave Engine");
    }

    @Test
    void importsIvysSingleClassCharacterWithACustomSkill() throws IOException {
        Character character = importService.importFromPdf(sampleFile("Ivy.pdf"), 1L, 6L);

        assertThat(character.getName()).isNotBlank();
        assertThat(character.getClasses()).hasSize(1);
        assertThat(character.getClasses().get(0).getSpellcasting()).isEmpty();
        assertThat(character.getSkills()).hasSize(19);
        assertThat(character.getSkills().stream()
                .anyMatch(s -> "Ki-Energy".equals(s.getSkillDefinition().getName())))
                .isTrue();
        assertThat(character.getSenses()).extracting(SenseEntry::getType, SenseEntry::getBaseValue)
                .contains(tuple(SenseType.DARKVISION, 60));
        // Sleight of Hand, Stealth, and Religion each fail to reconcile
        // against any ability+proficiency combination on this real PDF --
        // Sleight of Hand and Stealth each match cleanly under a different
        // proficiency level than their checkbox encodes (MUSYNC-97 already
        // noted the "checked" value isn't always a plain character), and
        // Religion doesn't reconcile under any combination at all (likely
        // an item/feat bonus baked into the flat number). This predates
        // MUSYNC-145's inference logic -- it's the first thing to actually
        // cross-check these numbers, correctly flagging a real ambiguity
        // this importer has no principled way to resolve on its own.
        assertThat(character.isManualReview()).isTrue();
        assertThat(character.getManualReviewReason()).contains("Sleight of Hand", "Stealth", "Religion");
    }

    @Test
    void importsSecondSheetsCharacterWithBlankOptionalFields() throws IOException {
        Character character = importService.importFromPdf(sampleFile("SecondSheet.pdf"), 1L, 7L);

        assertThat(character.getClasses()).hasSize(1);
        assertThat(character.getToolProficiencies()).isEmpty();
        assertThat(character.getSize()).isEqualTo(SizeEnum.MEDIUM);
        assertThat(character.isManualReview()).isFalse();
    }
}
