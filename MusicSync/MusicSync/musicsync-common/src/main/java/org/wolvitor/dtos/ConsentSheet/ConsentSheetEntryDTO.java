package org.wolvitor.dtos.ConsentSheet;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.ConsentColor;

// One row of a player's sheet: a topic, merged with that player's existing
// selection if any. `color` is null when the player hasn't picked yet -
// that's the "no sheet saved" case, not a 404.
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class ConsentSheetEntryDTO {
    private Long topicId;
    private String topicName;
    private String description;
    private ConsentColor color;
}
