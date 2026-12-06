package org.wolvitor.dtos.Backgrounds;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.dtos.Classes.FeatureDTO;

import java.util.List;

// One background with its parts and starting equipment. global: campaignId is
// null, so the background is read-only. gold is gold pieces only.
@Getter
@Setter
@NoArgsConstructor
public class BackgroundDTO {
    private Long id;
    private Long campaignId;
    private boolean global;
    private String name;
    private String description;
    private int gold;
    private List<FeatureDTO> features;
    private List<BackgroundEquipmentDTO> equipment;
}
