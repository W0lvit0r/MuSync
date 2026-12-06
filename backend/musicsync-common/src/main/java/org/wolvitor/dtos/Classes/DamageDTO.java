package org.wolvitor.dtos.Classes;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.DamageTypes;
import org.wolvitor.enums.ValueSource;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
public class DamageDTO {
    private Long id;
    private DamageDie die;
    private int amount;
    private Integer baseDamage;
    private DamageTypes damageType;

    // Bonus-damage passthrough (Task 6), read side -- mirrors the request
    // DTO's fields of the same name, set via setters only (see the fix
    // report: these were readable on the request DTO but never came back
    // on this one).
    private ValueSource valueSource;
    private Ability abilityRef;
    private Integer castQuantity;

    // Seeding spec D7: per-class-level damage steps (Task 6).
    private List<DamageScalingRowDTO> scalingRows;

    // Hand-written rather than @AllArgsConstructor, same reasoning as
    // DamageRequestDTO: this 5-arg shape is relied on by AbilityDtoMapper's
    // one call site, and widening the generated constructor every time a
    // field is added would be needless churn. New fields are set with
    // setters.
    public DamageDTO(Long id, DamageDie die, int amount, Integer baseDamage, DamageTypes damageType) {
        this.id = id;
        this.die = die;
        this.amount = amount;
        this.baseDamage = baseDamage;
        this.damageType = damageType;
    }
}
