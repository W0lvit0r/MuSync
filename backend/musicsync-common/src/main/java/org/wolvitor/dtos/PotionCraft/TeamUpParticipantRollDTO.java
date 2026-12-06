package org.wolvitor.dtos.PotionCraft;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.DieType;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class TeamUpParticipantRollDTO {
    private Long userId;
    private DieType die;
    private Integer bonus;
}
