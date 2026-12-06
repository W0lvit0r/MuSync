package org.wolvitor.dtos.CharacterSheet;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.Ability;

// One casting class of a character. Budgets and DCs are PER CLASS and are
// never merged: a Cleric 3 / Wizard 3 has two independent budgets and two
// different save DCs.
//
// No @AllArgsConstructor on purpose -- see SpellbookDTO.
@Getter
@Setter
@NoArgsConstructor
public class SpellbookClassDTO {

    // The character's class-entry id (character_classes.id), not the class
    // definition's -- it is what PUT .../spells/{spellId}?classId= takes.
    private Long classId;

    // The entry's own name, as imported; falls back to the linked global or
    // campaign class's name when the import left it blank.
    private String className;

    // From the entry's spell_classes row. Null when the imported sheet
    // carried no spellcasting row for this class.
    private Ability spellcastingAbility;

    // Save DC and attack bonus, with the flag saying whether they were
    // calculated or taken from the imported PDF.
    private SpellcastingValuesDTO spellcasting;

    // How many cantrips and spells this class may have. Null counts mean
    // UNKNOWN (a homebrew class with no seeded row) and render as "—",
    // never as zero.
    private SpellBudgetDTO budget;

    // What this class entry currently has prepared, counted through THIS
    // class entry only -- never the character's total.
    private int preparedCantrips;
    private int preparedSpells;
}
