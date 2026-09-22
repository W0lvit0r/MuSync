package org.wolvitor.dtos.Species;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.CreatureType;
import org.wolvitor.enums.SizeEnum;

import java.util.List;

// POST and PUT /species. parentId is read on POST only. On POST a null
// sizes/spellcastingAbilities/creatureType is copied from the parent (A6);
// on PUT sizes and spellcastingAbilities are required, [] for none (A5).
@Getter
@Setter
@NoArgsConstructor
public class SpeciesRequestDTO {
    private String name;
    private Long parentId;
    private String description;
    private List<SizeEnum> sizes;
    private CreatureType creatureType;
    private List<Ability> spellcastingAbilities;
}
