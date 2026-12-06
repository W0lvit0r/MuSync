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
public class DamageRequestDTO {
    private DamageDie die;
    private Integer amount;
    private Integer baseDamage;
    private DamageTypes damageType;

    // Bonus-damage passthrough (Task 6, seeding spec D6): mirrors
    // SpellDamageDTO's shape. Null valueSource means FLAT, same default as
    // the entity. abilityRef/castQuantity only matter for the non-FLAT
    // sources; the frontend resolves them, this is passthrough only.
    private ValueSource valueSource;
    private Ability abilityRef;
    private Integer castQuantity;

    // Seeding spec D7: per-class-level damage steps (Task 6).
    private List<DamageScalingRowDTO> scalingRows;

    // Hand-written rather than @AllArgsConstructor, same reasoning as
    // ActionRequestDTO: this 4-arg shape is relied on by many existing
    // callers, and widening it would break every one of them. New fields
    // are set with setters.
    public DamageRequestDTO(DamageDie die, Integer amount, Integer baseDamage, DamageTypes damageType) {
        this.die = die;
        this.amount = amount;
        this.baseDamage = baseDamage;
        this.damageType = damageType;
    }
}
