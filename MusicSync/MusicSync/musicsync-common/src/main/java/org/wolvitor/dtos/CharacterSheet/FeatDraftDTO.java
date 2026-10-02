package org.wolvitor.dtos.CharacterSheet;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

// Character creation B2b: one feat of a draft.
@Getter
@Setter
@NoArgsConstructor
public class FeatDraftDTO {
    // The stored row; null = a new feat.
    private Long id;
    // Null only for a kept PDF row without a catalogue feat (P10).
    private Long featId;
    // The FEAT choice the feat fills; null = not attached.
    private Long choiceFeatureId;
    // The feat's own picks (P7): options, "+1" abilities, proficiencies.
    private List<PickDraftDTO> picks = new ArrayList<>();
}
