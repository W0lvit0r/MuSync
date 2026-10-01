package org.wolvitor.dtos.CharacterSheet;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
public class CharacterCatalogDTO {
    private List<CatalogClassDTO> classes;
    private List<CatalogSpeciesDTO> species;
}
