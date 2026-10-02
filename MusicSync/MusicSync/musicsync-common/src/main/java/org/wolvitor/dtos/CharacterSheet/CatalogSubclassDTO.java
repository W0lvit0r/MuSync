package org.wolvitor.dtos.CharacterSheet;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.dtos.Classes.FeatureDTO;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CatalogSubclassDTO {
    private Long id;
    private String name;
    private boolean homebrew;
    private List<FeatureDTO> features;
    // B2b P3: the caster progression is set and not NONE.
    private boolean spellcaster;
}
