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
    // P7: option, "+1" ability and proficiency picks, one entry per choice;
    // spell and spellcasting-ability picks are left out.
    private List<PickDraftDTO> picks = new ArrayList<>();
    // F5: the prerequisites the character no longer meets, as text.
    private List<String> unmetPrerequisites = new ArrayList<>();
}
