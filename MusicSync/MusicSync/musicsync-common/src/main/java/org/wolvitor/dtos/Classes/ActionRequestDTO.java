package org.wolvitor.dtos.Classes;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.ActionType;
import org.wolvitor.enums.TimeUnit;

import java.util.List;

// Shared by both the "add action" and "edit action" endpoints -- same
// fields either way, so one request shape covers both (matches the
// project's YAGNI-driven "don't add a second near-identical DTO" habit).
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class ActionRequestDTO {
    private ActionType actionType;

    @JsonProperty("isAttack")
    private Boolean isAttack;

    private String description;
    private Long parentActionId;
    private Ability mainAbility;
    private Integer range;
    private Integer durationAmount;
    private TimeUnit durationUnit;
    private List<DamageRequestDTO> damages;
}
