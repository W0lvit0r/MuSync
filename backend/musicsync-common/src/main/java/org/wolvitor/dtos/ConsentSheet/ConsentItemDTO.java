package org.wolvitor.dtos.ConsentSheet;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// One entry of a campaign's consent-sheet blueprint, as the DM edits it.
// Unlike ConsentSheetEntryDTO this carries no color - it is the question,
// not anyone's answer.
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class ConsentItemDTO {
    private Long id;
    private String name;
    private String description;
    private Integer ordering;
}
