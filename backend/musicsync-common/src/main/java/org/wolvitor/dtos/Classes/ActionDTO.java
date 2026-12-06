package org.wolvitor.dtos.Classes;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.ActionType;
import org.wolvitor.enums.TimeUnit;

import java.util.List;

@Getter
@Setter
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

    // Short display label (BE-1). Set via its setter, like requiresAttunement
    // -- the hand-written constructor keeps the parameter list callers use.
    private String name;

    private Long parentActionId;
    private Ability mainAbility;
    private Integer range;
    private Integer durationAmount;
    private TimeUnit durationUnit;
    private List<DamageDTO> damages;

    // Item-owned Actions only (MUSYNC-221); always false for class Features.
    private boolean requiresAttunement;

    // Attack Actions only; stored, not yet applied to any roll.
    private Integer attackModifier;
    // True for the Action a WEAPON item generates from its stats (read-only).
    private boolean weaponAttack;

    // Mirrors Action.useCost (Task 5); always 1 on an item-owned Action.
    private int useCost;

    // Hand-written instead of @AllArgsConstructor: keeps the parameter list
    // existing callers use; requiresAttunement is set via its setter.
    public ActionDTO(Long id, ActionType actionType, boolean attack, String description, Long parentActionId,
                      Ability mainAbility, Integer range, Integer durationAmount, TimeUnit durationUnit,
                      List<DamageDTO> damages) {
        this.id = id;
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
