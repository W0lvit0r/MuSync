package org.wolvitor.dtos.PotionCraft;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class TeamUpParticipantRollResultDTO {
    private Long userId;
    private Integer roll;
    private Integer bonus;
    private Integer total;
}
