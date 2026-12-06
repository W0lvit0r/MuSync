package org.wolvitor.dtos.PotionCraft;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class TeamUpParticipantDTO {
    private Long userId;
    private String name;
    // null until this participant's first roll ("-" in the UI).
    private Integer lastRoll;
}
