package org.wolvitor.CharacterSheet.pdfimport;

import org.springframework.stereotype.Component;
import org.wolvitor.CharacterSheet.entities.Character;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class InventoryProficienciesImporter {

    // Generous upper bound for the open-ended "Eq Name{n}" / "Attuned
    // Name{n}" repeating rows -- real exports have been seen up to index
    // 55; this comfortably covers a much larger inventory without needing
    // to introspect which indices actually exist in a given PDF.
    private static final int MAX_ROW_INDEX = 200;

    private static final Pattern SECTION_HEADER = Pattern.compile("===\\s*([A-Z ]+?)\\s*===");

    public void apply(Map<String, String> fields, Character character) {
        character.setCopper(PdfValueParsing.parseSignedInt(fields.getOrDefault("CP", "")));
        character.setSilver(PdfValueParsing.parseSignedInt(fields.getOrDefault("SP", "")));
        character.setGold(PdfValueParsing.parseSignedInt(fields.getOrDefault("GP", "")));
        character.setElectrum(PdfValueParsing.parseSignedInt(fields.getOrDefault("EP", "")));
        character.setPlatinum(PdfValueParsing.parseSignedInt(fields.getOrDefault("PP", "")));

        character.setCarriedWeight(PdfValueParsing.parseWeightOrZero(fields.getOrDefault("Weight Carried", "")));
        character.setEncumberedWeight(PdfValueParsing.parseWeightOrZero(fields.getOrDefault("Encumbered", "")));
        character.setPushWeight(PdfValueParsing.parseWeightOrZero(fields.getOrDefault("PushDragLift", "")));

        character.setItems(flattenRows(fields, "Eq Name", "Eq Qty", "Eq Weight"));
        character.setAttunedItems(flattenAttunedRows(fields));

        applyProficienciesLang(fields.getOrDefault("ProficienciesLang", ""), character);
    }

    private String flattenRows(Map<String, String> fields, String namePrefix, String qtyPrefix, String weightPrefix) {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i <= MAX_ROW_INDEX; i++) {
            String name = fields.getOrDefault(namePrefix + i, "");
            if (name.isBlank()) {
                continue;
            }
            String qty = fields.getOrDefault(qtyPrefix + i, "");
            String weight = fields.getOrDefault(weightPrefix + i, "");
            appendRow(result, name, qty, weight);
        }
        return result.toString();
    }

    private String flattenAttunedRows(Map<String, String> fields) {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i <= MAX_ROW_INDEX; i++) {
            String name = fields.getOrDefault("Attuned Name" + i, "");
            if (name.isBlank()) {
                continue;
            }
            String qty = fields.getOrDefault("Attuned Qty" + i, "");
            // One confirmed sample names this field "AttunedWeight3" (no
            // space) instead of "Attuned Weight3" -- try the normal
            // spaced form first, falling back to the no-space form.
            String weight = fields.getOrDefault("Attuned Weight" + i, "");
            if (weight.isBlank()) {
                weight = fields.getOrDefault("AttunedWeight" + i, "");
            }
            appendRow(result, name, qty, weight);
        }
        return result.toString();
    }

    private void appendRow(StringBuilder result, String name, String qty, String weight) {
        if (!result.isEmpty()) {
            result.append("; ");
        }
        result.append(name.trim());
        if (!qty.isBlank()) {
            result.append(" x").append(qty.trim());
        }
        if (!weight.isBlank()) {
            result.append(" (").append(weight.trim()).append(")");
        }
    }

    private void applyProficienciesLang(String raw, Character character) {
        character.setArmorProficiencies("");
        character.setWeaponProficiencies("");
        character.setToolProficiencies("");
        character.setLanguages("");
        if (raw.isBlank()) {
            return;
        }
        Matcher matcher = SECTION_HEADER.matcher(raw);
        int previousHeaderEnd = -1;
        String previousHeaderName = null;
        while (matcher.find()) {
            if (previousHeaderName != null) {
                assignSection(character, previousHeaderName, raw.substring(previousHeaderEnd, matcher.start()).trim());
            }
            previousHeaderName = matcher.group(1).trim();
            previousHeaderEnd = matcher.end();
        }
        if (previousHeaderName != null) {
            assignSection(character, previousHeaderName, raw.substring(previousHeaderEnd).trim());
        }
    }

    private void assignSection(Character character, String headerName, String content) {
        switch (headerName) {
            case "ARMOR" -> character.setArmorProficiencies(content);
            case "WEAPONS" -> character.setWeaponProficiencies(content);
            case "TOOLS" -> character.setToolProficiencies(content);
            case "LANGUAGES" -> character.setLanguages(content);
            default -> { /* unrecognized section header -- ignored */ }
        }
    }
}
