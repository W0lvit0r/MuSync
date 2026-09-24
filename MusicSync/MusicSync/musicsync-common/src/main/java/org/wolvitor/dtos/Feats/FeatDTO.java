package org.wolvitor.dtos.Feats;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.dtos.Classes.FeatureDTO;

import java.util.List;

// One feat with its prerequisites and feature tree. global: campaignId is
// null, so the feat is read-only (D2).
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class FeatDTO {
    private Long id;
    private Long campaignId;
    private boolean global;
    private String name;
    private String description;
    private boolean repeatable;
    private List<FeatPrerequisiteDTO> prerequisites;
    private List<FeatureDTO> features;
}
