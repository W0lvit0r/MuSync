package org.wolvitor.dtos.CharacterSheet;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

// Part C2 P1: the editor's background. backgroundId null = no background.
@Getter
@Setter
@NoArgsConstructor
public class BackgroundDraftDTO {
    private Long backgroundId;
    private List<BackgroundReplacementDTO> replacements = new ArrayList<>();
    // P3: one entry per equipment row, in row order, naming the item chosen
    // (null = none chosen). Read only on the Finish that grants items.
    private List<Long> equipmentItemIds = new ArrayList<>();
}
