package org.wolvitor.dtos.PotionCraft;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class BrewStartResponseDTO {
    private Long sessionId;

    private Integer investedHours;

    private Integer brewingProgress;

    private Integer hours;

    private Integer dc;
}
