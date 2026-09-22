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
import org.wolvitor.CharacterSheet.pdfimport.SpeciesImportLinker;
import org.wolvitor.CharacterSheet.repos.CharacterRepository;
import org.wolvitor.CharacterSheet.repos.SkillDefinitionRepository;
import org.wolvitor.CharacterSheet.startup.SkillDefinitionSeeder;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Classes.repos.SpeciesRepository;
import org.wolvitor.Classes.repos.SubclassRepository;
import org.wolvitor.Classes.services.SpeciesCatalog;
import org.wolvitor.Classes.services.SpeciesLinker;
import org.wolvitor.Classes.services.SubclassCatalog;
import org.wolvitor.Classes.startup.GlobalClassSeeder;
import org.wolvitor.Inventory.repos.InventoryItemRepository;
import org.wolvitor.common.repos.CatalogItemRepository;
import org.wolvitor.enums.ArmorProficiency;
import org.wolvitor.enums.Language;
import org.wolvitor.enums.SenseType;
import org.wolvitor.enums.SizeEnum;
import org.wolvitor.enums.SpeedType;
import org.wolvitor.enums.ToolProficiency;
import org.wolvitor.enums.WeaponProficiency;

import java.io.IOException;
import java.io.InputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

@DataJpaTest
class CharacterImportServiceTest {

    @Autowired
    private CharacterRepository characterRepository;
    @Autowired
    private CharacterClassRepository characterClassRepository;
    @Autowired
    private SkillDefinitionRepository skillDefinitionRepository;
    @Autowired
    private CatalogItemRepository catalogItemRepository;
    @Autowired
    private InventoryItemRepository inventoryItemRepository;
    @Autowired
    private SubclassRepository subclassRepository;
    @Autowired
    private org.wolvitor.CharacterSheet.repos.CharacterClassEntryRepository characterClassEntryRepository;
    @Autowired
    private SpeciesRepository speciesRepository;

    private CharacterImportService importService;

    @BeforeEach
    void setUp() {
        new GlobalClassSeeder(characterClassRepository).onStartup();
        new SkillDefinitionSeeder(skillDefinitionRepository).onStartup();
        // D16: this test does NOT seed SubclassSelectionSeeder, so no global
        // class has a SUBCLASS_SELECTION feature and the importer's subclass
        // lookup is a no-op for every fixture below -- their manualReview
        // assertions are already true for unrelated reasons (item-catalog
        // and skill-reconciliation gaps), so no assertion here changes.
        importService = new CharacterImportService(
                characterRepository,
                new IdentityAbilitiesImporter(),
                new SpeciesImportLinker(new SpeciesCatalog(speciesRepository), new SpeciesLinker()),
                new ClassSpellcastingImporter(characterClassRepository, new SubclassCatalog(subclassRepository, characterClassRepository, characterClassEntryRepository)),
                new SkillsImporter(skillDefinitionRepository),
                new BattleDefensesImporter(),
                new InventoryProficienciesImporter(),
                new InventoryImportService(catalogItemRepository, inventoryItemRepository));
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
        assertThat(character.isManualReview()).isTrue();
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
        assertThat(character.getManualReviewReason()).contains("56 items could not be matched to the item catalog");

        // ProficienciesLang ground truth: "=== ARMOR === Heavy Armor, Light
        // Armor, Medium Armor, Shields / === WEAPONS === Martial Weapons,
        // Simple Weapons / === TOOLS === Alchemist's Supplies, Bagpipes,
        // Herbalism Kit, Playing Card Set, Tinker's Tools / === LANGUAGES
        // === Common, Halfling". All 5 raw tool entries now match --
        // HERBALISM_KIT was added to the enum after this real sample
        // turned up a gap in the epic's original fixed list.
        assertThat(character.getArmorProficiencies()).containsExactlyInAnyOrder(
                ArmorProficiency.HEAVY_ARMOR, ArmorProficiency.LIGHT_ARMOR,
                ArmorProficiency.MEDIUM_ARMOR, ArmorProficiency.SHIELDS);
        assertThat(character.getWeaponProficiencies()).containsExactlyInAnyOrder(
                WeaponProficiency.MARTIAL_WEAPONS, WeaponProficiency.SIMPLE_WEAPONS);
        assertThat(character.getToolProficiencies()).containsExactlyInAnyOrder(
                ToolProficiency.ALCHEMISTS_SUPPLIES, ToolProficiency.BAGPIPES, ToolProficiency.HERBALISM_KIT,
                ToolProficiency.PLAYING_CARD_SET, ToolProficiency.TINKERS_TOOLS);
        assertThat(character.getLanguages()).containsExactlyInAnyOrder(Language.COMMON, Language.HALFLING);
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

        // ProficienciesLang ground truth: no === ARMOR === section at all
        // (Ivy has no armor training); "=== WEAPONS === Shortsword, Simple
        // Weapons, Whip / === TOOLS === Alchemist's Supplies, Cobbler's
        // Tools, Tinker's Tools / === LANGUAGES === Common, Elvish, Sylvan,
        // Undercommon".
        assertThat(character.getArmorProficiencies()).isEmpty();
        assertThat(character.getWeaponProficiencies()).containsExactlyInAnyOrder(
                WeaponProficiency.SHORTSWORD, WeaponProficiency.SIMPLE_WEAPONS, WeaponProficiency.WHIP);
        assertThat(character.getToolProficiencies()).containsExactlyInAnyOrder(
                ToolProficiency.ALCHEMISTS_SUPPLIES, ToolProficiency.COBBLERS_TOOLS, ToolProficiency.TINKERS_TOOLS);
        assertThat(character.getLanguages()).containsExactlyInAnyOrder(
                Language.COMMON, Language.ELVISH, Language.SYLVAN, Language.UNDERCOMMON);
    }

    @Test
    void importsSecondSheetsCharacterWithBlankOptionalFields() throws IOException {
        Character character = importService.importFromPdf(sampleFile("SecondSheet.pdf"), 1L, 7L);

        assertThat(character.getClasses()).hasSize(1);
        assertThat(character.getToolProficiencies()).isEmpty();
        assertThat(character.getSize()).isEqualTo(SizeEnum.MEDIUM);
        assertThat(character.isManualReview()).isTrue();

        // ProficienciesLang ground truth: "=== ARMOR === Light Armor,
        // Medium Armor, Shields / === WEAPONS === Martial Weapons, Simple
        // Weapons / === LANGUAGES === Common" (no === TOOLS === section at
        // all, matching the blank-optional-fields theme of this fixture).
        assertThat(character.getArmorProficiencies()).containsExactlyInAnyOrder(
                ArmorProficiency.LIGHT_ARMOR, ArmorProficiency.MEDIUM_ARMOR, ArmorProficiency.SHIELDS);
        assertThat(character.getWeaponProficiencies()).containsExactlyInAnyOrder(
                WeaponProficiency.MARTIAL_WEAPONS, WeaponProficiency.SIMPLE_WEAPONS);
        assertThat(character.getLanguages()).containsExactly(Language.COMMON);
    }

    @Test
    void linksTheImportedSpeciesWhenItExists() throws IOException {
        Species leaf = speciesRepository.save(new Species(null, null, null, "Lightfoot Halfling"));

        Character character = importService.importFromPdf(sampleFile("GordonTumbleweed.pdf"), 1L, 5L);

        assertThat(character.getLinkedSpecies().getId()).isEqualTo(leaf.getId());
        assertThat(character.getManualReviewReason()).doesNotContain("Species '");
    }
}
