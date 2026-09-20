package org.wolvitor.dtos.CharacterSheet;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class SpellSlotsDTO {
    // Nine entries, spell levels 1..9. Always present, zero-filled.
    private int[] slotsByLevel;
    // Null for a character with no Warlock levels. Pact Magic is a
    // separate pool and is never added into slotsByLevel.
    private Integer pactSlots;
    private Integer pactSlotLevel;
}
