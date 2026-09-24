package org.wolvitor.CharacterSheet.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.mock.web.MockMultipartFile;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterFeat;
import org.wolvitor.CharacterSheet.entities.SenseEntry;
import org.wolvitor.CharacterSheet.entities.SpeedEntry;
import org.wolvitor.CharacterSheet.pdfimport.BattleDefensesImporter;
import org.wolvitor.CharacterSheet.pdfimport.ClassSpellcastingImporter;
import org.wolvitor.CharacterSheet.pdfimport.FeatImporter;
import org.wolvitor.CharacterSheet.pdfimport.IdentityAbilitiesImporter;
import org.wolvitor.CharacterSheet.pdfimport.InventoryProficienciesImporter;
import org.wolvitor.CharacterSheet.pdfimport.SkillsImporter;
import org.wolvitor.CharacterSheet.pdfimport.SpeciesImportLinker;
import org.wolvitor.CharacterSheet.repos.CharacterRepository;
import org.wolvitor.CharacterSheet.repos.SkillDefinitionRepository;
import org.wolvitor.CharacterSheet.startup.SkillDefinitionSeeder;
import org.wolvitor.Classes.entities.Feat;
import org.wolvitor.Classes.entities.FeatPrerequisite;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.FeaturePickCount;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Classes.repos.FeatRepository;
import org.wolvitor.Classes.repos.SpeciesRepository;
import org.wolvitor.Classes.repos.SubclassRepository;
import org.wolvitor.Classes.services.FeatCatalog;
import org.wolvitor.Classes.services.FeatPickRules;
import org.wolvitor.Classes.services.SpeciesCatalog;
import org.wolvitor.Classes.services.SpeciesLinker;
import org.wolvitor.Classes.services.SubclassCatalog;
import org.wolvitor.Classes.startup.GlobalClassSeeder;
import org.wolvitor.Inventory.repos.InventoryItemRepository;
import org.wolvitor.Spells.repos.SpellListRepository;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.common.repos.CatalogItemRepository;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AbilityPurpose;
import org.wolvitor.enums.ArmorProficiency;
import org.wolvitor.enums.FeatPrerequisiteType;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.Language;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.SelectionType;
import org.wolvitor.enums.SenseType;
import org.wolvitor.enums.SizeEnum;
import org.wolvitor.enums.SpeedType;
import org.wolvitor.enums.ToolProficiency;
import org.wolvitor.enums.WeaponProficiency;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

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
    @Autowired
    private FeatRepository featRepository;
    @Autowired
    private SpellRepository spellRepository;
    @Autowired
    private SpellListRepository spellListRepository;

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
                new InventoryImportService(catalogItemRepository, inventoryItemRepository),
                new FeatImporter(new FeatCatalog(featRepository), new FeatPickRules(spellRepository, spellListRepository)));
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

    // Feats D12/D13 on the real sheet: six feats in PDF order, none linked
    // (no feats exist in this test), each flagged "not found" (spec Rollout).
    @Test
    void gordonsFeatsAreKeptUnlinkedAndFlagged() throws IOException {
        Character character = importService.importFromPdf(sampleFile("GordonTumbleweed.pdf"), 1L, 5L);

        assertThat(character.getFeats()).extracting(CharacterFeat::getFeatName).containsExactly(
                "Resilient", "Ability Score Improvement", "Mobile", "Halfling Origin",
                "Tines tadellose Teestube - Spy", "Tough");
        assertThat(character.getFeats()).allSatisfy(row -> assertThat(row.getFeat()).isNull());
        assertThat(character.getManualReviewReason())
                .contains("Feat 'Resilient' not found")
                .contains("Feat 'Tines tadellose Teestube - Spy' not found");
    }

    // D14 on the real sheet: Resilient's "| Constitution •" line is picked.
    // D16: Mobile's prerequisites read classes, spellcasting and armor, so
    // they only hold if the feat step runs after those importers.
    @Test
    void gordonsResilientPickAndMobilesPrerequisitesUseTheImportedCharacter() throws IOException {
        Feat resilient = new Feat(null, null, "Resilient");
        Feature ability = new Feature(null, null, 1, "d", null, null, new ArrayList<>(), new ArrayList<>());
        ability.setName("Ability");
        ability.setKind(FeatureKind.CHOICE);
        ability.setSelectionType(SelectionType.ABILITY);
        ability.setAbilityPurpose(AbilityPurpose.SCORE_INCREASE);
        ability.getSelectionAbilities().addAll(List.of(Ability.values()));
        ability.getPickCounts().add(new FeaturePickCount(null, ability, 1, 1));
        ability.setFeat(resilient);
        resilient.getFeatures().add(ability);
        featRepository.save(resilient);

        Feat mobile = new Feat(null, null, "Mobile");
        FeatPrerequisite level = new FeatPrerequisite(null, mobile, 0, FeatPrerequisiteType.MIN_LEVEL);
        level.setValue(2);
        FeatPrerequisite caster = new FeatPrerequisite(null, mobile, 1, FeatPrerequisiteType.SPELLCASTING);
        FeatPrerequisite armor = new FeatPrerequisite(null, mobile, 2, FeatPrerequisiteType.PROFICIENCY);
        armor.setProficiencyCategory(ProficiencyCategory.ARMOR);
        armor.setProficiencyValue("HEAVY_ARMOR");
        mobile.getPrerequisites().addAll(List.of(level, caster, armor));
        featRepository.save(mobile);

        Character character = importService.importFromPdf(sampleFile("GordonTumbleweed.pdf"), 1L, 5L);

        CharacterFeat resilientRow = character.getFeats().get(0);
        assertThat(resilientRow.getFeat().getName()).isEqualTo("Resilient");
        assertThat(resilientRow.getPicks()).extracting(pick -> pick.getAbility()).containsExactly(Ability.CON);
        assertThat(character.getFeats().get(2).getFeat().getName()).isEqualTo("Mobile");
        assertThat(character.getManualReviewReason())
                .doesNotContain("Feat 'Resilient'")
                .doesNotContain("Feat 'Mobile'");
    }

    // D12: sheets without a FEATS block add no rows and no notes.
    @Test
    void ivyAndSecondSheetHaveNoFeats() throws IOException {
        Character ivy = importService.importFromPdf(sampleFile("Ivy.pdf"), 1L, 6L);
        Character second = importService.importFromPdf(sampleFile("SecondSheet.pdf"), 1L, 7L);

        assertThat(ivy.getFeats()).isEmpty();
        assertThat(second.getFeats()).isEmpty();
        assertThat(ivy.getManualReviewReason()).doesNotContain("Feat '");
        assertThat(second.getManualReviewReason()).doesNotContain("Feat '");
    }
}
