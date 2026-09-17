package org.wolvitor.CharacterSheet.pdfimport;

// One "Eq …" or "Attuned …" row of a D&D Beyond export, as written in the
// PDF (quantity and weight are raw text, "" when the field is blank).
public record EquipmentRow(String name, String quantity, String weight) {
}
