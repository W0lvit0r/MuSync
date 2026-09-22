package org.wolvitor.dtos.Species;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// PUT /species-entries/{characterId}: null unlinks.
@Getter
@Setter
@NoArgsConstructor
public class SpeciesEntryRequestDTO {
    private Long speciesId;
}
