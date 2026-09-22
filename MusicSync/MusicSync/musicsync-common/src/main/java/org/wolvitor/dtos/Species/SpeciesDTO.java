package org.wolvitor.dtos.Species;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.dtos.Classes.FeatureDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.CreatureType;
import org.wolvitor.enums.SizeEnum;

import java.util.List;

// One species with its visible subspecies (A4). campaignId null = global
// (read-only). leaf: no subspecies, so it may own features and be linked (D3).
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class SpeciesDTO {
    private Long id;
    private Long campaignId;
    private Long parentId;
    private String name;
    private String description;
    private List<SizeEnum> sizes;
    private CreatureType creatureType;
    private List<Ability> spellcastingAbilities;
    private boolean leaf;
    private List<FeatureDTO> features;
    private List<SpeciesDTO> subspecies;
}
