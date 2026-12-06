package org.wolvitor.CharacterSheet.pdfimport;

import org.junit.jupiter.api.Test;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.enums.ArmorProficiency;
import org.wolvitor.enums.Language;
import org.wolvitor.enums.ToolProficiency;
import org.wolvitor.enums.WeaponProficiency;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class InventoryProficienciesImporterTest {

    private final InventoryProficienciesImporter importer = new InventoryProficienciesImporter();

    @Test
    void populatesCurrencyFromItsFiveLetterFields() {
        Map<String, String> fields = new HashMap<>();
        fields.put("CP", "20");
        fields.put("SP", "1");
        fields.put("GP", "510");
        fields.put("EP", "0");
        fields.put("PP", "0");
        Character character = new Character();

        importer.apply(fields, character);

        assertThat(character.getCopper()).isEqualTo(20);
        assertThat(character.getSilver()).isEqualTo(1);
        assertThat(character.getGold()).isEqualTo(510);
        assertThat(character.getElectrum()).isEqualTo(0);
        assertThat(character.getPlatinum()).isEqualTo(0);
    }

    @Test
    void populatesWeightFieldsStrippingTheLbSuffixAndDefaultingBlankToZero() {
        Map<String, String> fields = new HashMap<>();
        fields.put("Weight Carried", "200 lb.");
        fields.put("Encumbered", "225 lb.");
        fields.put("PushDragLift", "");
        Character character = new Character();

        importer.apply(fields, character);

        assertThat(character.getCarriedWeight()).isEqualTo(200);
        assertThat(character.getEncumberedWeight()).isEqualTo(225);
        assertThat(character.getPushWeight()).isZero();
    }

    @Test
    void flattensNonEmptyEquipmentRowsAcrossOpenEndedIndicesIntoOneString() {
        Map<String, String> fields = new HashMap<>();
        fields.put("Eq Name0", "Bag of Holding");
        fields.put("Eq Qty0", "1");
        fields.put("Eq Weight0", "15 lb.");
        fields.put("Eq Name1", "Cloak of the Manta Ray");
        fields.put("Eq Qty1", "1");
        fields.put("Eq Weight1", "--");
        fields.put("Eq Name2", "");
        Character character = new Character();

        importer.apply(fields, character);

        assertThat(character.getItems())
                .isEqualTo("Bag of Holding x1 (15 lb.); Cloak of the Manta Ray x1 (--)");
    }

    @Test
    void flattensAttunedItemsTolerantOfTheNoSpaceAttunedWeightFieldNameQuirk() {
        Map<String, String> fields = new HashMap<>();
        fields.put("Attuned Name1", "Ember Boots");
        fields.put("Attuned Qty1", "1");
        fields.put("Attuned Weight1", "--");
        fields.put("Attuned Name3", "Molaesmyrian Weave Engine");
        fields.put("Attuned Qty3", "1");
        fields.put("AttunedWeight3", "--");
        Character character = new Character();

        importer.apply(fields, character);

        assertThat(character.getAttunedItems())
                .isEqualTo("Ember Boots x1 (--); Molaesmyrian Weave Engine x1 (--)");
    }

    @Test
    void splitsProficienciesLangOnItsSectionHeadersIntoTypedSets() {
        Map<String, String> fields = new HashMap<>();
        fields.put("ProficienciesLang",
                "=== ARMOR ===\nHeavy Armor, Light Armor\n\n=== WEAPONS ===\nMartial Weapons\n\n"
                        + "=== TOOLS ===\nAlchemist's Supplies\n\n=== LANGUAGES ===\nCommon, Elvish");
        Character character = new Character();

        importer.apply(fields, character);

        assertThat(character.getArmorProficiencies())
                .containsExactlyInAnyOrder(ArmorProficiency.HEAVY_ARMOR, ArmorProficiency.LIGHT_ARMOR);
        assertThat(character.getWeaponProficiencies()).containsExactly(WeaponProficiency.MARTIAL_WEAPONS);
        assertThat(character.getToolProficiencies()).containsExactly(ToolProficiency.ALCHEMISTS_SUPPLIES);
        assertThat(character.getLanguages()).containsExactlyInAnyOrder(Language.COMMON, Language.ELVISH);
        assertThat(character.isManualReview()).isFalse();
    }

    // The vehicles and the two extra gaming sets; names match case-insensitively, as the PHB writes
    // "vehicles (land)" in lower case.
    @Test
    void matchesVehiclesAndEveryGamingSetCaseInsensitively() {
        Map<String, String> fields = new HashMap<>();
        fields.put("ProficienciesLang",
                "=== TOOLS ===\nVehicles (land), Vehicles (Water), Dragonchess set, Three-Dragon Ante Set, Dice Set");
        Character character = new Character();

        importer.apply(fields, character);

        assertThat(character.getToolProficiencies()).containsExactlyInAnyOrder(
                ToolProficiency.VEHICLES_LAND, ToolProficiency.VEHICLES_WATER, ToolProficiency.DRAGONCHESS_SET,
                ToolProficiency.THREE_DRAGON_ANTE_SET, ToolProficiency.DICE_SET);
        assertThat(character.isManualReview()).isFalse();
    }

    @Test
    void parsesCommaContainingWeaponNamesAsSinglePhraseMatchesRatherThanSplittingThem() {
        Map<String, String> fields = new HashMap<>();
        fields.put("ProficienciesLang",
                "=== WEAPONS ===\nSimple Weapons, Crossbow, Light, Crossbow, Hand, Crossbow, Heavy, Whip");
        Character character = new Character();

        importer.apply(fields, character);

        assertThat(character.getWeaponProficiencies()).containsExactlyInAnyOrder(
                WeaponProficiency.SIMPLE_WEAPONS, WeaponProficiency.CROSSBOW_LIGHT,
                WeaponProficiency.CROSSBOW_HAND, WeaponProficiency.CROSSBOW_HEAVY, WeaponProficiency.WHIP);
        assertThat(character.isManualReview()).isFalse();
    }

    @Test
    void aMissingSectionResultsInAnEmptySetRatherThanFailing() {
        Map<String, String> fields = new HashMap<>();
        fields.put("ProficienciesLang",
                "=== ARMOR ===\nLight Armor, Medium Armor, Shields\n\n=== WEAPONS ===\nMartial Weapons, Simple Weapons\n\n"
                        + "=== LANGUAGES ===\nCommon");
        Character character = new Character();

        importer.apply(fields, character);

        assertThat(character.getToolProficiencies()).isEmpty();
        assertThat(character.getArmorProficiencies()).containsExactlyInAnyOrder(
                ArmorProficiency.LIGHT_ARMOR, ArmorProficiency.MEDIUM_ARMOR, ArmorProficiency.SHIELDS);
        assertThat(character.getLanguages()).containsExactly(Language.COMMON);
    }

    @Test
    void aCompletelyBlankProficienciesLangLeavesAllFourSetsEmpty() {
        Character character = new Character();

        importer.apply(new HashMap<>(), character);

        assertThat(character.getArmorProficiencies()).isEmpty();
        assertThat(character.getWeaponProficiencies()).isEmpty();
        assertThat(character.getToolProficiencies()).isEmpty();
        assertThat(character.getLanguages()).isEmpty();
        assertThat(character.isManualReview()).isFalse();
    }

    // A real D&D Beyond export can contain a tool the enum still doesn't
    // cover (e.g. a non-PHB tool; Disguise/Forgery/Poisoner's were added by
    // derived-sheet-values A9). That's a permanent gap, not a truncation --
    // there's more content after it in
    // the blob, so it's skipped silently rather than flagged, matching
    // BattleDefensesImporter's precedent for an unmatched Defendable.
    @Test
    void anUnmatchedTokenInTheMiddleOfASectionIsSkippedSilentlyNotFlagged() {
        Map<String, String> fields = new HashMap<>();
        fields.put("ProficienciesLang",
                "=== TOOLS ===\nAlchemist's Supplies, Gaming Console, Tinker's Tools\n\n=== LANGUAGES ===\nCommon");
        Character character = new Character();

        importer.apply(fields, character);

        assertThat(character.getToolProficiencies())
                .containsExactlyInAnyOrder(ToolProficiency.ALCHEMISTS_SUPPLIES, ToolProficiency.TINKERS_TOOLS);
        assertThat(character.isManualReview()).isFalse();
        assertThat(character.getManualReviewReason()).isNull();
    }

    // Confirmed gap from a real sample (Gordon Tumbleweed's PDF) -- fixed
    // by extending ToolProficiency rather than dropping the entry.
    @Test
    void herbalismKitIsARecognizedToolProficiency() {
        Map<String, String> fields = new HashMap<>();
        fields.put("ProficienciesLang", "=== TOOLS ===\nHerbalism Kit\n\n=== LANGUAGES ===\nCommon");
        Character character = new Character();

        importer.apply(fields, character);

        assertThat(character.getToolProficiencies()).containsExactly(ToolProficiency.HERBALISM_KIT);
    }

    // D&D Beyond hard-truncates ProficienciesLang once a character has
    // enough proficiencies, with no marker in the file -- the only signal
    // is that parsing the last section ends on a fragment that doesn't
    // match any known value, instead of a clean entry boundary.
    @Test
    void anUnrecognizedTrailingFragmentInTheFinalSectionFlagsManualReviewInsteadOfDroppingIt() {
        Map<String, String> fields = new HashMap<>();
        fields.put("ProficienciesLang",
                "=== LANGUAGES ===\nCommon, Elvish, Underc");
        Character character = new Character();

        importer.apply(fields, character);

        assertThat(character.getLanguages()).containsExactlyInAnyOrder(Language.COMMON, Language.ELVISH);
        assertThat(character.isManualReview()).isTrue();
        assertThat(character.getManualReviewReason()).contains("Underc");
    }

    @Test
    void aDanglingTrailingCommaInTheFinalSectionFlagsManualReview() {
        Map<String, String> fields = new HashMap<>();
        fields.put("ProficienciesLang", "=== LANGUAGES ===\nCommon, Elvish,");
        Character character = new Character();

        importer.apply(fields, character);

        assertThat(character.getLanguages()).containsExactlyInAnyOrder(Language.COMMON, Language.ELVISH);
        assertThat(character.isManualReview()).isTrue();
    }

    @Test
    void aDanglingTrailingCommaAfterTheLastMatchedWeaponFlagsManualReview() {
        Map<String, String> fields = new HashMap<>();
        fields.put("ProficienciesLang", "=== WEAPONS ===\nMartial Weapons,");
        Character character = new Character();

        importer.apply(fields, character);

        assertThat(character.getWeaponProficiencies()).containsExactly(WeaponProficiency.MARTIAL_WEAPONS);
        assertThat(character.isManualReview()).isTrue();
    }

    @Test
    void anUnmatchedTrailingWeaponFragmentFlagsManualReview() {
        Map<String, String> fields = new HashMap<>();
        fields.put("ProficienciesLang", "=== WEAPONS ===\nSimple Weapons, Crossbow, Lig");
        Character character = new Character();

        importer.apply(fields, character);

        assertThat(character.getWeaponProficiencies()).containsExactly(WeaponProficiency.SIMPLE_WEAPONS);
        assertThat(character.isManualReview()).isTrue();
    }

    @Test
    void readsEquipmentRowsInIndexOrderSkippingBlankNames() {
        Map<String, String> fields = new HashMap<>();
        fields.put("Eq Name3", "Torch");
        fields.put("Eq Qty3", "9");
        fields.put("Eq Weight3", "9 lb.");
        fields.put("Eq Name0", "Backpack");
        fields.put("Eq Name1", "");
        fields.put("Eq Qty1", "5");

        List<EquipmentRow> rows = InventoryProficienciesImporter.readEquipmentRows(fields);

        assertThat(rows).containsExactly(
                new EquipmentRow("Backpack", "", ""),
                new EquipmentRow("Torch", "9", "9 lb."));
    }

    @Test
    void readsAttunedRowsWithTheNoSpaceWeightQuirk() {
        Map<String, String> fields = new HashMap<>();
        fields.put("Attuned Name1", "Ember Boots");
        fields.put("Attuned Qty1", "1");
        fields.put("Attuned Weight1", "--");
        fields.put("Attuned Name3", "Molaesmyrian Weave Engine");
        fields.put("Attuned Qty3", "1");
        fields.put("AttunedWeight3", "2 lb.");

        assertThat(InventoryProficienciesImporter.readAttunedRows(fields)).containsExactly(
                new EquipmentRow("Ember Boots", "1", "--"),
                new EquipmentRow("Molaesmyrian Weave Engine", "1", "2 lb."));
    }

    @Test
    void flattensRowsInTheExistingFormat() {
        assertThat(InventoryProficienciesImporter.flatten(List.of(
                new EquipmentRow(" Bag of Holding ", "1", "15 lb."),
                new EquipmentRow("Torch", "", ""),
                new EquipmentRow("Rope", "2", ""))))
                .isEqualTo("Bag of Holding x1 (15 lb.); Torch; Rope x2");
        assertThat(InventoryProficienciesImporter.flatten(List.of())).isEmpty();
    }
}
