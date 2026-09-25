package org.wolvitor.dtos.Classes;

import com.fasterxml.jackson.annotation.JsonProperty;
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
@NoArgsConstructor
public class ActionRequestDTO {
    private ActionType actionType;

    // Named "attack", not "isAttack" -- same reasoning as ActionDTO's
    // "attack" field (see the plan's Global Constraints): keeps every
    // boolean field in this domain free of an "is" prefix on the Java
    // side, with @JsonProperty alone responsible for the wire name.
    @JsonProperty("isAttack")
    private Boolean attack;

    private String description;

    // Short display label (BE-1). Set via its setter, like requiresAttunement
    // -- the hand-written constructor keeps the parameter list callers use.
    private String name;

    private Long parentActionId;
    private Ability mainAbility;
    private Integer range;
    private Integer durationAmount;
    private TimeUnit durationUnit;
    private List<DamageRequestDTO> damages;

    // Item routes only; class routes reject true.
    private Boolean requiresAttunement;

    // Attack Actions only.
    private Integer attackModifier;

    // Feature actions only (Task 5); item routes reject non-null. Null = 1
    // (Action.useCost's own default).
    private Integer useCost;

    // Hand-written instead of @AllArgsConstructor: keeps the parameter list
    // existing callers use; requiresAttunement is set via its setter.
    public ActionRequestDTO(ActionType actionType, Boolean attack, String description, Long parentActionId,
                             Ability mainAbility, Integer range, Integer durationAmount, TimeUnit durationUnit,
                             List<DamageRequestDTO> damages) {
        this.actionType = actionType;
        this.attack = attack;
        this.description = description;
        this.parentActionId = parentActionId;
        this.mainAbility = mainAbility;
        this.range = range;
        this.durationAmount = durationAmount;
        this.durationUnit = durationUnit;
        this.damages = damages;
    }
}
