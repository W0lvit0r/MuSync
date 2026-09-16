package org.wolvitor.dtos.Classes;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.RegainAt;

import java.util.List;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class FeatureDTO {
    private Long id;
    private int level;
    private String description;
    private Integer maxUses;
    private RegainAt regainAt;
    private List<ActionDTO> actions;
    private List<PassiveDTO> passives;
}
