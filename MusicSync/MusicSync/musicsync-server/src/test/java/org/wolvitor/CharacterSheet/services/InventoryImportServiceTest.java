package org.wolvitor.CharacterSheet.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.repos.CharacterRepository;
import org.wolvitor.Inventory.entities.InventoryItem;
import org.wolvitor.Inventory.repos.InventoryItemRepository;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.common.repos.CatalogItemRepository;
import org.wolvitor.enums.ItemType;
import org.wolvitor.enums.Rarity;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

@DataJpaTest
class InventoryImportServiceTest {

    private static final long CAMPAIGN_ID = 1L;

    @Autowired
    private CatalogItemRepository catalogItemRepository;
    @Autowired
    private InventoryItemRepository inventoryItemRepository;
    @Autowired
    private CharacterRepository characterRepository;

    private InventoryImportService service;
    private Character character;
    private final Map<String, String> fields = new HashMap<>();
    private int equipmentIndex;
    private int attunedIndex;

    @BeforeEach
    void setUp() {
        service = new InventoryImportService(catalogItemRepository, inventoryItemRepository);
        Character fresh = new Character();
        fresh.setCampaignId(CAMPAIGN_ID);
        fresh.setOwnerId(5L);
        fresh.setName("Importee");
        character = characterRepository.save(fresh);
    }

    private CatalogItem global(String name) {
        return catalogItemRepository.save(new CatalogItem(null, name, null, ItemType.GEAR, Rarity.COMMON, 1.0));
    }

    private CatalogItem campaignItem(String name, boolean attunable, long campaignId) {
        CatalogItem item = new CatalogItem(null, name, null, ItemType.MAGIC_ITEMS, Rarity.RARE, 1.0);
        item.setCampaignId(campaignId);
        item.setAttunable(attunable);
        return catalogItemRepository.save(item);
    }

    private void equipment(String name, String qty) {
        fields.put("Eq Name" + equipmentIndex, name);
        fields.put("Eq Qty" + equipmentIndex, qty);
        fields.put("Eq Weight" + equipmentIndex, "--");
        equipmentIndex++;
    }

    private void attuned(String name) {
        fields.put("Attuned Name" + attunedIndex, name);
        fields.put("Attuned Qty" + attunedIndex, "1");
        attunedIndex++;
    }

    private List<InventoryItem> entries() {
        return inventoryItemRepository.findByCharacterIdOrderByIdAsc(character.getId());
    }

    @Test
    void matchesExactNamesIgnoringCaseAndSurroundingSpaces() {
        CatalogItem torch = global("Torch");
        equipment("  TORCH ", "3");
        equipment("Torches", "1");

        service.importInventory(fields, character);

        assertThat(entries()).extracting(e -> e.getCatalogItem().getId(), InventoryItem::getQuantity)
                .containsExactly(tuple(torch.getId(), 3));
        assertThat(entries().get(0).getCharacterId()).isEqualTo(character.getId());
        assertThat(entries().get(0).getUserId()).isEqualTo(5L);
        assertThat(entries().get(0).getCampaignId()).isEqualTo(CAMPAIGN_ID);
        assertThat(character.getItems()).isEqualTo("Torches x1 (--)");
    }

    @Test
    void aCampaignItemBeatsAGlobalItemAndOtherCampaignsDontCount() {
        global("Dagger");
        CatalogItem homebrew = campaignItem("dagger", false, CAMPAIGN_ID);
        campaignItem("Kusarigama", false, 2L);
        equipment("Dagger", "1");
        equipment("Kusarigama", "1");

        service.importInventory(fields, character);

        assertThat(entries()).singleElement()
                .satisfies(entry -> assertThat(entry.getCatalogItem().getId()).isEqualTo(homebrew.getId()));
        assertThat(character.getItems()).isEqualTo("Kusarigama x1 (--)");
    }

    @Test
    void quantitiesDefaultToOne() {
        CatalogItem rope = global("Rope");
        CatalogItem chalk = global("Chalk");
        CatalogItem bell = global("Bell");
        CatalogItem torch = global("Torch");
        equipment("Rope", "");
        equipment("Chalk", "a few");
        equipment("Bell", "0");
        equipment("Torch", " 4 ");

        service.importInventory(fields, character);

        assertThat(entries()).extracting(e -> e.getCatalogItem().getId(), InventoryItem::getQuantity)
                .containsExactly(tuple(rope.getId(), 1), tuple(chalk.getId(), 1), tuple(bell.getId(), 1), tuple(torch.getId(), 4));
    }

    @Test
    void duplicateStackableRowsAreMergedAndAttunableRowsAreCopies() {
        CatalogItem flask = global("Glasflasche");
        CatalogItem ring = campaignItem("Ring of Warning", true, CAMPAIGN_ID);
        equipment("Glasflasche", "2");
        equipment("Ring of Warning", "2");
        equipment("Glasflasche", "2");

        service.importInventory(fields, character);

        assertThat(entries()).extracting(e -> e.getCatalogItem().getId(), InventoryItem::getQuantity, InventoryItem::isStackable)
                .containsExactlyInAnyOrder(
                        tuple(flask.getId(), 4, true),
                        tuple(ring.getId(), 1, false),
                        tuple(ring.getId(), 1, false));
        assertThat(character.isManualReview()).isFalse();
        assertThat(character.getItems()).isEmpty();
    }

    @Test
    void anAttunableRowAddsAtMost20CopiesAndTheCappedRowsAreNamedInANote() {
        CatalogItem ring = campaignItem("Ring of Warning", true, CAMPAIGN_ID);
        CatalogItem amulet = campaignItem("Amulet of Health", true, CAMPAIGN_ID);
        CatalogItem cloak = campaignItem("Cloak of Elvenkind", true, CAMPAIGN_ID);
        global("Torch");
        equipment("Ring of Warning", "25");
        equipment("Cloak of Elvenkind", "20");
        equipment("Amulet of Health", "21");
        equipment("ring of warning ", "30");
        equipment("Amulet of Health", "2000000000");
        equipment("Tenacity (9)", "1");
        attuned("Torch");

        service.importInventory(fields, character);

        Map<Long, Long> copiesByItem = entries().stream()
                .filter(entry -> !entry.isStackable())
                .collect(Collectors.groupingBy(e -> e.getCatalogItem().getId(), Collectors.counting()));
        assertThat(copiesByItem).containsExactlyInAnyOrderEntriesOf(Map.of(
                ring.getId(), 40L,
                cloak.getId(), 20L,
                amulet.getId(), 40L));
        assertThat(character.isManualReview()).isTrue();
        assertThat(character.getManualReviewReason()).isEqualTo(
                "1 item could not be matched to the item catalog — see Items.; "
                        + "Listed as attuned but not attunable: Torch; "
                        + "More than 20 copies of an attunable item — only 20 added: Ring of Warning, Amulet of Health");
    }

    @Test
    void stackSumsStopAtTheLargestQuantity() {
        CatalogItem torch = global("Torch");
        CatalogItem chalk = global("Chalk");
        equipment("Torch", "2147483647");
        equipment("Torch", "5");
        equipment("Chalk", "2147483648");

        service.importInventory(fields, character);

        assertThat(entries()).extracting(e -> e.getCatalogItem().getId(), InventoryItem::getQuantity)
                .containsExactly(tuple(torch.getId(), Integer.MAX_VALUE), tuple(chalk.getId(), 1));
        assertThat(character.isManualReview()).isFalse();
    }

    @Test
    void attunedRowsFlagTheEquipmentCopyInsteadOfAddingOne() {
        CatalogItem boots = campaignItem("Ember Boots", true, CAMPAIGN_ID);
        equipment("Ember Boots", "1");
        attuned("ember boots");

        service.importInventory(fields, character);

        assertThat(entries()).singleElement().satisfies(entry -> {
            assertThat(entry.getCatalogItem().getId()).isEqualTo(boots.getId());
            assertThat(entry.isAttuned()).isTrue();
        });
        assertThat(character.getAttunedItems()).isEmpty();
    }

    @Test
    void anAttunedRowWithoutAnEquipmentRowCreatesTheAttunedCopy() {
        CatalogItem boots = campaignItem("Ember Boots", true, CAMPAIGN_ID);
        attuned("Ember Boots");

        service.importInventory(fields, character);

        assertThat(entries()).singleElement().satisfies(entry -> {
            assertThat(entry.getCatalogItem().getId()).isEqualTo(boots.getId());
            assertThat(entry.isAttuned()).isTrue();
            assertThat(entry.getQuantity()).isEqualTo(1);
        });
    }

    @Test
    void twoCopiesAttunedTwiceAreBothAttuned() {
        campaignItem("Ring of Warning", true, CAMPAIGN_ID);
        equipment("Ring of Warning", "2");
        attuned("Ring of Warning");
        attuned("Ring of Warning");

        service.importInventory(fields, character);

        assertThat(entries()).hasSize(2).allSatisfy(entry -> assertThat(entry.isAttuned()).isTrue());
    }

    @Test
    void onlyThreeItemsAreAttunedAndTheRestIsNamedInANote() {
        for (String name : List.of("Ring A", "Ring B", "Ring C", "Ring D", "Ring E")) {
            campaignItem(name, true, CAMPAIGN_ID);
            equipment(name, "1");
            attuned(name);
        }

        service.importInventory(fields, character);

        assertThat(entries()).filteredOn(InventoryItem::isAttuned)
                .extracting(e -> e.getCatalogItem().getName())
                .containsExactly("Ring A", "Ring B", "Ring C");
        assertThat(entries()).hasSize(5);
        assertThat(character.isManualReview()).isTrue();
        assertThat(character.getManualReviewReason()).isEqualTo("More than 3 attuned items — not attuned: Ring D, Ring E");
    }

    @Test
    void attunedRowsOfNonAttunableItemsOnlyAddANote() {
        global("Torch");
        equipment("Torch", "1");
        attuned("Torch");

        service.importInventory(fields, character);

        assertThat(entries()).singleElement().satisfies(entry -> assertThat(entry.isAttuned()).isFalse());
        assertThat(character.getManualReviewReason()).isEqualTo("Listed as attuned but not attunable: Torch");
    }

    @Test
    void unmatchedRowsStayInTheTextFieldsWithOneCountNote() {
        global("Torch");
        character.setManualReviewReason("Skills don't add up");
        equipment("Torch", "1");
        equipment("Tenacity (9)", "1");
        equipment("Echo", "1");
        equipment("Echo", "1");
        equipment("Mace of Infernal Duality", "1");
        attuned("Mace of Infernal Duality");
        attuned("Amulet of Second Life");

        service.importInventory(fields, character);

        assertThat(character.getItems())
                .isEqualTo("Tenacity (9) x1 (--); Echo x1 (--); Echo x1 (--); Mace of Infernal Duality x1 (--)");
        assertThat(character.getAttunedItems()).isEqualTo("Mace of Infernal Duality x1; Amulet of Second Life x1");
        assertThat(character.isManualReview()).isTrue();
        assertThat(character.getManualReviewReason())
                .isEqualTo("Skills don't add up; 5 items could not be matched to the item catalog — see Items.");
    }

    @Test
    void oneUnmatchedRowUsesTheSingular() {
        equipment("Tenacity (9)", "1");

        service.importInventory(fields, character);

        assertThat(character.getManualReviewReason()).isEqualTo("1 item could not be matched to the item catalog — see Items.");
    }

    @Test
    void catalogItemsWithoutANameAreSkipped() {
        global(null);
        global("   ");
        CatalogItem nameless = campaignItem(null, true, CAMPAIGN_ID);
        CatalogItem torch = global("Torch");
        equipment("Torch", "2");
        equipment("Unknown Trinket", "1");

        service.importInventory(fields, character);

        assertThat(entries()).extracting(e -> e.getCatalogItem().getId(), InventoryItem::getQuantity)
                .containsExactly(tuple(torch.getId(), 2));
        assertThat(entries()).noneSatisfy(entry -> assertThat(entry.getCatalogItem().getId()).isEqualTo(nameless.getId()));
        assertThat(character.getItems()).isEqualTo("Unknown Trinket x1 (--)");
    }

    @Test
    void noRowsChangeNothing() {
        service.importInventory(fields, character);

        assertThat(entries()).isEmpty();
        assertThat(character.getItems()).isEmpty();
        assertThat(character.getAttunedItems()).isEmpty();
        assertThat(character.isManualReview()).isFalse();
    }
}
