package org.wolvitor.CharacterSheet.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.mock.web.MockMultipartFile;
import org.wolvitor.CharacterSheet.entities.Character;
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
import org.wolvitor.Inventory.entities.InventoryItem;
import org.wolvitor.Inventory.repos.InventoryItemRepository;
import org.wolvitor.Spells.repos.SpellListRepository;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.common.repos.CatalogItemRepository;
import org.wolvitor.enums.ItemType;
import org.wolvitor.enums.Rarity;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

// MUSYNC-236: the three real D&D Beyond exports against a small catalog of
// SRD items (global) and the players' homebrew attunable items (campaign 1).
@DataJpaTest
class CharacterImportInventoryTest {

    private static final long CAMPAIGN_ID = 1L;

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
                new ImportAdjustmentService(new org.wolvitor.CharacterSheet.derived.SheetCalculator()));

        for (String name : List.of("Dagger", "Backpack", "Chain Mail", "Bedroll", "Torch", "Crossbow Bolts", "Rations (1 day)")) {
            catalogItemRepository.save(new CatalogItem(null, name, null, ItemType.GEAR, Rarity.COMMON, 1.0));
        }
        for (String name : List.of("Ember Boots", "Mace of Infernal Duality", "Molaesmyrian Weave Engine",
                "Ring of Warning", "Gloves of the Venturous Fighter", "Amulet of Second Life")) {
            CatalogItem item = new CatalogItem(null, name, null, ItemType.MAGIC_ITEMS, Rarity.RARE, 1.0);
            item.setAttunable(true);
            item.setCampaignId(CAMPAIGN_ID);
            catalogItemRepository.save(item);
        }
        CatalogItem flask = new CatalogItem(null, "Glasflasche", null, ItemType.MISC, Rarity.COMMON, 0.5);
        flask.setCampaignId(CAMPAIGN_ID);
        catalogItemRepository.save(flask);
    }

    private MockMultipartFile sampleFile(String filename) throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/character-sheets/" + filename)) {
            return new MockMultipartFile("file", filename, "application/pdf", in.readAllBytes());
        }
    }

    private Map<String, InventoryItem> entriesByName(Character character) {
        return inventoryItemRepository.findByCharacterIdOrderByIdAsc(character.getId()).stream()
                .collect(Collectors.toMap(entry -> entry.getCatalogItem().getName(), entry -> entry));
    }

    @Test
    void gordonsMatchedRowsBecomeEntriesAndHisThreeAttunedItemsAreAttuned() throws IOException {
        Character gordon = importService.importFromPdf(sampleFile("GordonTumbleweed.pdf"), CAMPAIGN_ID, 5L);

        List<InventoryItem> entries = inventoryItemRepository.findByCharacterIdOrderByIdAsc(gordon.getId());
        Map<String, InventoryItem> byName = entriesByName(gordon);
        assertThat(entries).hasSize(11);
        assertThat(byName).containsOnlyKeys("Ember Boots", "Mace of Infernal Duality", "Molaesmyrian Weave Engine",
                "Chain Mail", "Backpack", "Crossbow Bolts", "Dagger", "Glasflasche", "Bedroll", "Rations (1 day)", "Torch");
        assertThat(byName.get("Crossbow Bolts").getQuantity()).isEqualTo(20);
        assertThat(byName.get("Torch").getQuantity()).isEqualTo(9);
        assertThat(byName.get("Rations (1 day)").getQuantity()).isEqualTo(10);
        assertThat(byName.get("Glasflasche").getQuantity()).isEqualTo(4);
        assertThat(entries).filteredOn(InventoryItem::isAttuned)
                .extracting(entry -> entry.getCatalogItem().getName())
                .containsExactlyInAnyOrder("Ember Boots", "Mace of Infernal Duality", "Molaesmyrian Weave Engine");

        // 56 equipment rows, 12 of them matched (Glasflasche twice).
        assertThat(gordon.isManualReview()).isTrue();
        assertThat(gordon.getManualReviewReason()).contains("44 items could not be matched to the item catalog — see Items.");
        assertThat(gordon.getItems()).contains("Bag of Holding", "Shield", "Molotov-Cocktail*").doesNotContain("Backpack");
        assertThat(gordon.getAttunedItems()).isEmpty();
    }

    @Test
    void ivysAttunedItemsAreAttunedAndHerSkillNoteIsKept() throws IOException {
        Character ivy = importService.importFromPdf(sampleFile("Ivy.pdf"), CAMPAIGN_ID, 6L);

        List<InventoryItem> entries = inventoryItemRepository.findByCharacterIdOrderByIdAsc(ivy.getId());
        assertThat(entries).extracting(entry -> entry.getCatalogItem().getName()).containsExactlyInAnyOrder(
                "Ring of Warning", "Gloves of the Venturous Fighter", "Amulet of Second Life",
                "Backpack", "Bedroll", "Rations (1 day)", "Torch");
        assertThat(entries).filteredOn(InventoryItem::isAttuned).hasSize(3);
        assertThat(entriesByName(ivy).get("Torch").getQuantity()).isEqualTo(10);

        // 56 equipment rows, 7 matched ("Echo" is listed twice and counted twice).
        assertThat(ivy.getManualReviewReason())
                .contains("Sleight of Hand")
                .contains("49 items could not be matched to the item catalog — see Items.");
        assertThat(ivy.getItems()).contains("Echo x1").contains("Kusarigama");
    }

    @Test
    void secondSheetsRowsAllStayUnmatched() throws IOException {
        Character character = importService.importFromPdf(sampleFile("SecondSheet.pdf"), CAMPAIGN_ID, 7L);

        assertThat(inventoryItemRepository.findByCharacterIdOrderByIdAsc(character.getId())).isEmpty();
        assertThat(character.isManualReview()).isTrue();
        // A9: no species exist in this test, so the RACE note comes first.
        assertThat(character.getManualReviewReason())
                .startsWith("Species '")
                .contains("' not found; ")
                .endsWith("3 items could not be matched to the item catalog — see Items.");
        assertThat(character.getItems()).contains("Eurus Orb (Blue)", "Eurus Orb (Purple)", "Eurus Orb (Green)");
    }

    @Test
    void importingInAnotherCampaignIgnoresThisCampaignsHomebrew() throws IOException {
        Character gordon = importService.importFromPdf(sampleFile("GordonTumbleweed.pdf"), 2L, 5L);

        assertThat(entriesByName(gordon)).containsOnlyKeys(
                "Chain Mail", "Backpack", "Crossbow Bolts", "Dagger", "Bedroll", "Rations (1 day)", "Torch");
        assertThat(gordon.getAttunedItems())
                .contains("Ember Boots", "Mace of Infernal Duality", "Molaesmyrian Weave Engine");
    }
}
