package org.wolvitor.Classes.entities;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.ConditionEffectMode;
import org.wolvitor.enums.Conditions;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "condition_effects")
public class ConditionEffect extends Effect {

    @Enumerated(EnumType.STRING)
    private Conditions condition;

    @Enumerated(EnumType.STRING)
    private ConditionEffectMode mode;
}
