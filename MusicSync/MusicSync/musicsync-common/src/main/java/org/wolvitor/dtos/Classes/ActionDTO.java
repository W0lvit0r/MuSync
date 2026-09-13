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

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class ActionDTO {
    private Long id;
    private ActionType actionType;

    // @JsonProperty pins the wire name to "isAttack" (matching the epic's
    // and the FE contract's field name) regardless of Lombok's generated
    // isAttack()/setAttack() accessor names for the "attack" field below.
    @JsonProperty("isAttack")
    private boolean attack;

    private String description;
    private Long parentActionId;
    private Ability mainAbility;
    private Integer range;
    private Integer durationAmount;
    private TimeUnit durationUnit;
    private List<DamageDTO> damages;
}
