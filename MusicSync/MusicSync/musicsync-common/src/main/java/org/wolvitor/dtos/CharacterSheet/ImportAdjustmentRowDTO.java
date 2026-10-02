package org.wolvitor.dtos.CharacterSheet;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// One "Imported adjustment" row a PDF import left on a character: a fixed
// delta the owner or DM may delete. Ids are per table, so (kind, id) is the key.
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ImportAdjustmentRowDTO {
    // VALUE | SAVE | SKILL | SPEED | SENSE
    private String kind;
    private Long id;
    // slot name / ability / skill name / speed or sense type
    private String target;
    private Integer value;
}
