package org.wolvitor.dtos.Species;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.Ability;

// One character's species link in DM-Space. species is the raw PDF text.
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class SpeciesEntryDTO {
    private Long characterId;
    private String characterName;
    private String species;
    private Long speciesId;
    private String linkedSpeciesName;
    private Ability speciesSpellcastingAbility;
}
