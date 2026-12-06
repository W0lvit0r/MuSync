package org.wolvitor.dtos.CharacterSheet;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

// Character creation B2b: one stored feat row as the editor prefills it.
@Getter
@Setter
@NoArgsConstructor
public class EditorFeatDTO {
    // The stored row.
    private Long id;
    // Null for a PDF feat the import did not find in the catalogue (P10).
    private Long featId;
    // The row's name (the PDF text for an imported feat).
    private String featName;
    // The FEAT choice the feat fills; null = not attached.
    private Long choiceFeatureId;
    // P7 / B3a P6: option, "+1" ability, proficiency and spell picks and a
    // spellcasting ability picked among several, one entry per choice; only
    // the automatic one-ability spellcasting pick is left out.
    private List<PickDraftDTO> picks = new ArrayList<>();
    // F5: the prerequisites the character no longer meets, as text.
    private List<String> unmetPrerequisites = new ArrayList<>();
}
