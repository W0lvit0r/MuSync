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
    // Part A P2 / B1 P2: the standard skills, by name.
    private List<CatalogSkillDTO> skills;
    // B2b: the feats the campaign can see (globals, then its homebrew).
    private List<CatalogFeatDTO> feats;
    // Part C2: the backgrounds the campaign can see (globals, then its homebrew).
    private List<CatalogBackgroundDTO> backgrounds;
}
