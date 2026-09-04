package org.wolvitor.dtos.PotionCraft;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.dtos.common.CatalogItemDTO;
import org.wolvitor.enums.BrewOutcome;
import org.wolvitor.enums.TeamUpMode;

import java.util.List;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class TeamUpRollResponseDTO {
    private TeamUpMode mode;
    private List<TeamUpParticipantRollResultDTO> results;
    private Integer highest;

    // Learning mode only: userIds whose learnedAmount just reached the
    // recipe's DC on this roll (they've left the Team-Up). Empty otherwise.
    private List<Long> finishedUserIds;

    // Brewing mode only: null in Learning mode.
    private Integer investedHours;
    private Integer brewingProgress;
    private BrewOutcome outcome;
    private CatalogItemDTO resultItem;
}
