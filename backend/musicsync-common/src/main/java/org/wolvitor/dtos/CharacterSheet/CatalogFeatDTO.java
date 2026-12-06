package org.wolvitor.dtos.CharacterSheet;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.dtos.Classes.FeatureDTO;
import org.wolvitor.dtos.Feats.FeatPrerequisiteDTO;

import java.util.ArrayList;
import java.util.List;

// Character creation B2b: a feat the campaign can see, for the editor's feat
// picker and its prerequisite mirror (mapped as the DM feat routes map it).
@Getter
@Setter
@NoArgsConstructor
public class CatalogFeatDTO {
    private Long id;
    private String name;
    private boolean homebrew;
    private String description;
    private boolean repeatable;
    private List<FeatPrerequisiteDTO> prerequisites = new ArrayList<>();
    private List<FeatureDTO> features = new ArrayList<>();
}
