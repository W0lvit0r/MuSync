package org.wolvitor.CharacterSheet.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.pdfimport.EquipmentRow;
import org.wolvitor.CharacterSheet.pdfimport.InventoryProficienciesImporter;
import org.wolvitor.CharacterSheet.pdfimport.ManualReviewNotes;
import org.wolvitor.Inventory.entities.InventoryItem;
import org.wolvitor.Inventory.repos.InventoryItemRepository;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.common.repos.CatalogItemRepository;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

// Turns a D&D Beyond export's equipment rows into the imported character's
// inventory (MUSYNC-195). Runs inside CharacterImportService's transaction,
// after the character was saved. Rows are matched by exact, case-insensitive
// name; D&D Beyond lists attuned items in the equipment rows as well, so
// attuned rows only mark entries. Whatever doesn't match stays in the
// character's text fields for manual review.
@Service
@RequiredArgsConstructor
public class InventoryImportService {

    static final int MAX_ATTUNED_ITEMS = 3;
    // The quantity comes from an uploaded PDF: one attunable row must not
    // create an unbounded number of rows. Same limit as one add request
    // (CharacterInventoryService.MAX_COPIES_PER_REQUEST).
    static final int MAX_COPIES_PER_ROW = 20;

    // Campaign items before global ones, then by id: the first item per name wins.
    private static final Comparator<CatalogItem> MATCH_PRIORITY = Comparator
            .comparing((CatalogItem item) -> item.getCampaignId() == null)
            .thenComparing(CatalogItem::getId);

    private final CatalogItemRepository catalogItemRepository;
    private final InventoryItemRepository inventoryItemRepository;

    public void importInventory(Map<String, String> fields, Character character) {
        Map<String, CatalogItem> catalog = catalogByName(character.getCampaignId());

        List<EquipmentRow> unmatchedEquipment = new ArrayList<>();
        Map<Long, InventoryItem> stacks = new LinkedHashMap<>();
        Map<Long, Deque<InventoryItem>> unattunedCopies = new HashMap<>();
        // Row names by key: each capped name is listed once, as first written.
        Map<String, String> tooManyCopies = new LinkedHashMap<>();
        for (EquipmentRow row : InventoryProficienciesImporter.readEquipmentRows(fields)) {
            CatalogItem item = catalog.get(key(row.name()));
            if (item == null) {
                unmatchedEquipment.add(row);
                continue;
            }
            int quantity = parseQuantity(row.quantity());
            if (item.isAttunable()) {
                if (quantity > MAX_COPIES_PER_ROW) {
                    tooManyCopies.putIfAbsent(key(row.name()), row.name().trim());
                }
                for (int i = 0; i < Math.min(quantity, MAX_COPIES_PER_ROW); i++) {
                    InventoryItem copy = inventoryItemRepository.save(newEntry(character, item, 1));
                    unattunedCopies.computeIfAbsent(item.getId(), id -> new ArrayDeque<>()).add(copy);
                }
            } else {
                InventoryItem stack = stacks.computeIfAbsent(item.getId(), id -> newEntry(character, item, 0));
                stack.setQuantity(saturatedSum(stack.getQuantity(), quantity));
            }
        }
        stacks.values().forEach(inventoryItemRepository::save);

        List<EquipmentRow> unmatchedAttuned = new ArrayList<>();
        List<String> notAttunable = new ArrayList<>();
        List<String> overLimit = new ArrayList<>();
        int attunedCount = 0;
        for (EquipmentRow row : InventoryProficienciesImporter.readAttunedRows(fields)) {
            CatalogItem item = catalog.get(key(row.name()));
            if (item == null) {
                unmatchedAttuned.add(row);
            } else if (!item.isAttunable()) {
                notAttunable.add(row.name().trim());
            } else if (attunedCount >= MAX_ATTUNED_ITEMS) {
                overLimit.add(row.name().trim());
            } else {
                InventoryItem copy = unattunedCopies.getOrDefault(item.getId(), new ArrayDeque<>()).pollFirst();
                if (copy == null) {
                    copy = newEntry(character, item, 1);
                }
                copy.setAttuned(true);
                inventoryItemRepository.save(copy);
                attunedCount++;
            }
        }

        character.setItems(InventoryProficienciesImporter.flatten(unmatchedEquipment));
        character.setAttunedItems(InventoryProficienciesImporter.flatten(unmatchedAttuned));
        addNotes(character, unmatchedEquipment, unmatchedAttuned, notAttunable, overLimit,
                List.copyOf(tooManyCopies.values()));
    }

    private static void addNotes(Character character, List<EquipmentRow> unmatchedEquipment,
                                 List<EquipmentRow> unmatchedAttuned, List<String> notAttunable,
                                 List<String> overLimit, List<String> tooManyCopies) {
        // D&D Beyond lists attuned items in both lists -- don't count them twice.
        Set<String> unmatchedEquipmentKeys = unmatchedEquipment.stream()
                .map(row -> key(row.name()))
                .collect(Collectors.toSet());
        long unmatchedCount = unmatchedEquipment.size() + unmatchedAttuned.stream()
                .filter(row -> !unmatchedEquipmentKeys.contains(key(row.name())))
                .count();
        if (unmatchedCount > 0) {
            ManualReviewNotes.flag(character, unmatchedCount + (unmatchedCount == 1 ? " item" : " items")
                    + " could not be matched to the item catalog — see Items.");
        }
        if (!notAttunable.isEmpty()) {
            ManualReviewNotes.flag(character, "Listed as attuned but not attunable: " + String.join(", ", notAttunable));
        }
        if (!overLimit.isEmpty()) {
            ManualReviewNotes.flag(character, "More than " + MAX_ATTUNED_ITEMS + " attuned items — not attuned: "
                    + String.join(", ", overLimit));
        }
        if (!tooManyCopies.isEmpty()) {
            ManualReviewNotes.flag(character, "More than " + MAX_COPIES_PER_ROW + " copies of an attunable item — only "
                    + MAX_COPIES_PER_ROW + " added: " + String.join(", ", tooManyCopies));
        }
    }

    // Items without a name can't be matched (a row's name is never blank) and
    // must not break the import; the API requires a name, older rows may lack one.
    private Map<String, CatalogItem> catalogByName(Long campaignId) {
        Map<String, CatalogItem> byName = new HashMap<>();
        catalogItemRepository.findVisibleToCampaign(campaignId, null, null).stream()
                .filter(item -> item.getName() != null && !item.getName().isBlank())
                .sorted(MATCH_PRIORITY)
                .forEach(item -> byName.putIfAbsent(key(item.getName()), item));
        return byName;
    }

    private static String key(String name) {
        return name.trim().toLowerCase(Locale.ROOT);
    }

    // Blank, unparsable or non-positive quantities count as one piece.
    private static int parseQuantity(String raw) {
        try {
            return Math.max(1, Integer.parseInt(raw.trim()));
        } catch (NumberFormatException e) {
            return 1;
        }
    }

    // Two huge rows of one item must not overflow into a negative stack.
    private static int saturatedSum(int a, int b) {
        return (int) Math.min(Integer.MAX_VALUE, (long) a + b);
    }

    private static InventoryItem newEntry(Character character, CatalogItem item, int quantity) {
        return InventoryItem.forCharacter(character.getCampaignId(), character.getOwnerId(), character.getId(), item, quantity);
    }
}
