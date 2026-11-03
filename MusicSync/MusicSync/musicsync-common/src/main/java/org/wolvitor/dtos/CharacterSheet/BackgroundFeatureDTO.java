package org.wolvitor.dtos.CharacterSheet;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Part C2: a granted part or picked option of the linked background, on the sheet.
@Getter
@Setter
@NoArgsConstructor
public class BackgroundFeatureDTO {
    private String name;
    private String description;
}
