package org.wolvitor.dtos.CharacterSheet;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.SpeedType;

import java.util.List;

// No null case here (unlike CalculatedValueDTO) -- Speeds/Senses are
// sparse lists, so an entry only ever exists at all when the importer
// found a real value for it. See the design doc's null-value rule.
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class SpeedEntryDTO {
    private SpeedType type;
    private int value;
    private List<ModificationDTO> modifications;
}
