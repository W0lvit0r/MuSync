package org.wolvitor.CharacterSheet.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.mock.web.MockMultipartFile;
import org.wolvitor.CharacterSheet.derived.Derived;
import org.wolvitor.CharacterSheet.derived.SheetCalculator;
import org.wolvitor.CharacterSheet.derived.SheetFixtures;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterFeat;
import org.wolvitor.CharacterSheet.entities.SenseEntry;
import org.wolvitor.CharacterSheet.entities.SpeedEntry;
import org.wolvitor.CharacterSheet.pdfimport.BattleDefensesImporter;
import org.wolvitor.CharacterSheet.pdfimport.ClassSpellcastingImporter;
import org.wolvitor.CharacterSheet.pdfimport.FeatImporter;
import org.wolvitor.CharacterSheet.pdfimport.IdentityAbilitiesImporter;
import org.wolvitor.CharacterSheet.pdfimport.InventoryProficienciesImporter;
import org.wolvitor.CharacterSheet.pdfimport.PdfFormFields;
import org.wolvitor.CharacterSheet.pdfimport.PdfValueParsing;
import org.wolvitor.CharacterSheet.pdfimport.SkillsImporter;
import org.wolvitor.CharacterSheet.pdfimport.SpeciesImportLinker;
import org.wolvitor.CharacterSheet.repos.CharacterRepository;
import org.wolvitor.CharacterSheet.repos.SkillDefinitionRepository;
import org.wolvitor.CharacterSheet.startup.SkillDefinitionSeeder;
import org.wolvitor.CharacterSheet.utils.CharacterDtoAssembler;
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
import org.wolvitor.Modifications.entities.CharacterValueModification;
import org.wolvitor.Modifications.entities.Modification;
import org.wolvitor.Spells.repos.SpellListRepository;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.common.repos.CatalogItemRepository;
import org.wolvitor.dtos.CharacterSheet.CalculatedValueDTO;
import org.wolvitor.dtos.CharacterSheet.CharacterDTO;
import org.wolvitor.dtos.CharacterSheet.CharacterSkillDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AbilityPurpose;
import org.wolvitor.enums.AdjustableValue;
import org.wolvitor.enums.ArmorProficiency;
import org.wolvitor.enums.FeatPrerequisiteType;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.Language;
import org.wolvitor.enums.ModificationType;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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
                new FeatImporter(new FeatCatalog(featRepository), new FeatPickRules(spellRepository,
                        new org.wolvitor.Spells.services.ClassSpellLists(spellListRepository, characterClassRepository))),
                new ImportAdjustmentService(new SheetCalculator()));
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
        assertThat(character.isImported()).isTrue();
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

    // B2a D10/D11: the PDF's scores are final. A linked species that raises
    // scores is offset by "Imported adjustment" rows, so the sheet keeps them.
    @Test
    void importSetsTheFlagAndKeepsScores() throws IOException {
        Species leaf = new Species(null, null, null, "Lightfoot Halfling");
        Feature increase = SheetFixtures.feature("Ability Score Increase", 1, SheetFixtures.passive("Ability Score Increase",
                SheetFixtures.onValue(AdjustableValue.STRENGTH, SheetFixtures.flat(ModificationType.BONUS, 2)),
                SheetFixtures.onValue(AdjustableValue.INTELLIGENCE, SheetFixtures.flat(ModificationType.BONUS, 1))));
        leaf.adopt(increase);
        leaf.getFeatures().add(increase);
        speciesRepository.save(leaf);

        Character character = importService.importFromPdf(sampleFile("GordonTumbleweed.pdf"), 1L, 5L);

        assertThat(character.isImported()).isTrue();
        assertThat(character.getLinkedSpecies().getId()).isEqualTo(leaf.getId());
        Map<Ability, Derived> scores = new SheetCalculator().derive(character).abilityScores();
        assertThat(scores.get(Ability.STR).value()).isEqualTo(character.getStrength());
        assertThat(scores.get(Ability.DEX).value()).isEqualTo(character.getDexterity());
        assertThat(scores.get(Ability.CON).value()).isEqualTo(character.getConstitution());
        assertThat(scores.get(Ability.INT).value()).isEqualTo(character.getIntelligence());
        assertThat(scores.get(Ability.WIS).value()).isEqualTo(character.getWisdom());
        assertThat(scores.get(Ability.CHA).value()).isEqualTo(character.getCharisma());
        assertThat(character.getValueModifications())
                .filteredOn(ImportAdjustmentService::isAdjustment)
                .extracting(CharacterValueModification::getSlot, Modification::getValue)
                .contains(tuple(AdjustableValue.STRENGTH, -2), tuple(AdjustableValue.INTELLIGENCE, -1));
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

    // D4 end to end on the three real D&D Beyond exports: after import, the
    // derived sheet (the DTO the client reads) shows the PDF's own numbers.
    // Ground truth is read straight from the PDF's form fields.
    @ParameterizedTest
    @ValueSource(strings = {"GordonTumbleweed.pdf", "Ivy.pdf", "SecondSheet.pdf"})
    void importedSheetShowsThePdfNumbers(String filename) throws IOException {
        MockMultipartFile file = sampleFile(filename);
        Map<String, String> pdf;
        try (PDDocument document = PDDocument.load(file.getBytes())) {
            pdf = PdfFormFields.read(document);
        }

        Character character = importService.importFromPdf(file, 1L, 5L);
        CharacterDTO dto = new CharacterDtoAssembler(new SheetCalculator()).toDto(character);

        Map<String, Integer> expected = new LinkedHashMap<>();
        Map<String, Integer> actual = new LinkedHashMap<>();
        compare(expected, actual, pdf, "AC", dto.getArmorClass());
        compare(expected, actual, pdf, "Init", dto.getInitiative());
        compare(expected, actual, pdf, "MaxHP", dto.getMaxHp());
        compare(expected, actual, pdf, "Passive1", dto.getPassivePerception());
        compare(expected, actual, pdf, "Passive2", dto.getPassiveInsight());
        compare(expected, actual, pdf, "Passive3", dto.getPassiveInvestigation());
        compare(expected, actual, pdf, "ProfBonus", dto.getProficiencyBonus());
        compare(expected, actual, pdf, "ST Strength", dto.getSavingThrowStrength());
        compare(expected, actual, pdf, "ST Dexterity", dto.getSavingThrowDexterity());
        compare(expected, actual, pdf, "ST Constitution", dto.getSavingThrowConstitution());
        compare(expected, actual, pdf, "ST Intelligence", dto.getSavingThrowIntelligence());
        compare(expected, actual, pdf, "ST Wisdom", dto.getSavingThrowWisdom());
        compare(expected, actual, pdf, "ST Charisma", dto.getSavingThrowCharisma());
        SKILL_FIELDS.forEach((skillName, field) ->
                compare(expected, actual, pdf, field, skill(dto, skillName).getModifier()));

        assertThat(expected).isNotEmpty();
        // D4 preserves what the sheet showed before derivation (ImportedValues.fromStoredColumns).
        // Where that already differed from the PDF, the pre-epic number is kept, not the PDF's.
        expected.putAll(PRE_EPIC_DISPLAY_DIFFERS_FROM_PDF.getOrDefault(filename, Map.of()));
        assertThat(actual).isEqualTo(expected);
    }

    // Values the pre-epic sheet already showed differently from the PDF, and D4 therefore keeps:
    // - Ivy: the PDF's Religion/Sleight of Hand/Stealth include bonuses the stored ability +
    //   proficiency can't explain (the importer flags all three for manual review).
    // - SecondSheet: every PDF save is one higher than ability modifier + PB (an item bonus);
    //   the stored savingThrow<A> columns hold only the ability modifier.
    private static final Map<String, Map<String, Integer>> PRE_EPIC_DISPLAY_DIFFERS_FROM_PDF = Map.of(
            "Ivy.pdf", Map.of("Religion", 3, "SleightofHand", 4, "Stealth", 7),
            "SecondSheet.pdf", Map.of("ST Strength", 1, "ST Dexterity", 0, "ST Constitution", 3,
                    "ST Intelligence", 1, "ST Wisdom", 2, "ST Charisma", 4));

    // SkillsImporter's standard-skill modifier fields (verified against real D&D Beyond exports).
    private static final Map<String, String> SKILL_FIELDS = new LinkedHashMap<>();

    static {
        SKILL_FIELDS.put("Acrobatics", "Acrobatics");
        SKILL_FIELDS.put("Animal Handling", "Animal");
        SKILL_FIELDS.put("Arcana", "Arcana");
        SKILL_FIELDS.put("Athletics", "Athletics");
        SKILL_FIELDS.put("Deception", "Deception");
        SKILL_FIELDS.put("History", "History");
        SKILL_FIELDS.put("Insight", "Insight");
        SKILL_FIELDS.put("Intimidation", "Intimidation");
        SKILL_FIELDS.put("Investigation", "Investigation");
        SKILL_FIELDS.put("Medicine", "Medicine");
        SKILL_FIELDS.put("Nature", "Nature");
        SKILL_FIELDS.put("Perception", "Perception");
        SKILL_FIELDS.put("Performance", "Performance");
        SKILL_FIELDS.put("Persuasion", "Persuasion");
        SKILL_FIELDS.put("Religion", "Religion");
        SKILL_FIELDS.put("Sleight of Hand", "SleightofHand");
        SKILL_FIELDS.put("Stealth", "Stealth");
        SKILL_FIELDS.put("Survival", "Survival");
    }

    // Records the PDF's number and the DTO's number for one field; a blank PDF field is skipped.
    private static void compare(Map<String, Integer> expected, Map<String, Integer> actual,
                                Map<String, String> pdf, String field, CalculatedValueDTO value) {
        Integer number = PdfValueParsing.parseSignedInt(pdf.getOrDefault(field, ""));
        if (number == null) {
            return;
        }
        expected.put(field, number);
        actual.put(field, value == null ? null : value.getValue());
    }

    private static CharacterSkillDTO skill(CharacterDTO dto, String name) {
        return dto.getSkills().stream().filter(s -> name.equals(s.getSkillName())).findFirst().orElseThrow();
    }
}
