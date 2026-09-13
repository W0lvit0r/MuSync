package org.wolvitor.dtos.Classes;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.RegainAt;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class FeatureRequestDTO {
    private Integer level;
    private String description;
    private Integer maxUses;
    private RegainAt regainAt;
}
