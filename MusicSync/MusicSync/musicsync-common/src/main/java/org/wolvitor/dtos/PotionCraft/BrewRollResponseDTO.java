package org.wolvitor.dtos.PotionCraft;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.dtos.common.CatalogItemDTO;
import org.wolvitor.enums.BrewOutcome;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class BrewRollResponseDTO {
    private Integer roll;

    private Integer total;

    private Integer brewingProgress;

    private Integer investedHours;

    private BrewOutcome outcome;

    private CatalogItemDTO resultItem;
}
