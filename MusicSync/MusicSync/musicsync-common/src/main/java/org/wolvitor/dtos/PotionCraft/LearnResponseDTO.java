package org.wolvitor.dtos.PotionCraft;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class LearnResponseDTO {
    private Integer roll;

    private Integer total;

    private Integer learnedAmount;

    private Boolean learned;
}
