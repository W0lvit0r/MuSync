package org.wolvitor.dtos.PotionCraft;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.TeamUpMode;

import java.util.List;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class TeamUpSessionDTO {
    private Long id;
    private Long campaignId;
    private Long recipeId;
    private TeamUpMode mode;
    // Both null in Learning mode - there's no shared progress, each
    // participant's own learnedAmount lives on their PlayerRecipeProgress.
    private Integer investedHours;
    private Integer brewingProgress;
    private List<TeamUpParticipantDTO> participants;
    // false on the final broadcast that ends the Team-Up (abort, brewing
    // success/failure, or everyone finished learning) - tells every
    // participant's client to close the modal.
    private boolean active;
}
