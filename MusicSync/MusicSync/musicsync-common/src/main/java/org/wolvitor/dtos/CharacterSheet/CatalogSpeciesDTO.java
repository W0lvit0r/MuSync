package org.wolvitor.dtos.CharacterSheet;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.dtos.Classes.FeatureDTO;
import org.wolvitor.enums.SizeEnum;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
public class CatalogSpeciesDTO {
    private Long id;
    private String name;
    private boolean homebrew;
    private Long parentId;
    // True for a leaf (no subspecies); parents are not pickable.
    private boolean selectable;
    private List<SizeEnum> sizes;
    private List<FeatureDTO> features;
}
