package org.wolvitor.CharacterSheet.pdfimport;

import org.junit.jupiter.api.Test;
import org.wolvitor.CharacterSheet.entities.Character;

import java.util.HashMap;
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
    void splitsProficienciesLangOnItsSectionHeaders() {
        Map<String, String> fields = new HashMap<>();
        fields.put("ProficienciesLang",
                "=== ARMOR ===\nHeavy Armor, Light Armor\n\n=== WEAPONS ===\nMartial Weapons\n\n"
                        + "=== TOOLS ===\nAlchemist's Supplies\n\n=== LANGUAGES ===\nCommon, Elvish");
        Character character = new Character();

        importer.apply(fields, character);

        assertThat(character.getArmorProficiencies()).isEqualTo("Heavy Armor, Light Armor");
        assertThat(character.getWeaponProficiencies()).isEqualTo("Martial Weapons");
        assertThat(character.getToolProficiencies()).isEqualTo("Alchemist's Supplies");
        assertThat(character.getLanguages()).isEqualTo("Common, Elvish");
    }

    @Test
    void aMissingSectionResultsInAnEmptyValueRatherThanFailing() {
        Map<String, String> fields = new HashMap<>();
        fields.put("ProficienciesLang",
                "=== ARMOR ===\nLight Armor, Medium Armor, Shields\n\n=== WEAPONS ===\nMartial Weapons, Simple Weapons\n\n"
                        + "=== LANGUAGES ===\nCommon");
        Character character = new Character();

        importer.apply(fields, character);

        assertThat(character.getToolProficiencies()).isEmpty();
        assertThat(character.getArmorProficiencies()).isEqualTo("Light Armor, Medium Armor, Shields");
        assertThat(character.getLanguages()).isEqualTo("Common");
    }

    @Test
    void aCompletelyBlankProficienciesLangLeavesAllFourFieldsEmpty() {
        Character character = new Character();

        importer.apply(new HashMap<>(), character);

        assertThat(character.getArmorProficiencies()).isEmpty();
        assertThat(character.getWeaponProficiencies()).isEmpty();
        assertThat(character.getToolProficiencies()).isEmpty();
        assertThat(character.getLanguages()).isEmpty();
    }
}
