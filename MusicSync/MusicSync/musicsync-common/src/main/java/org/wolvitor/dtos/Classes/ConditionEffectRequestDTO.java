package org.wolvitor.dtos.Classes;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.ConditionEffectMode;
import org.wolvitor.enums.Conditions;

@Getter
@Setter
@NoArgsConstructor
public class ConditionEffectRequestDTO extends EffectRequestDTO {
    private Conditions condition;
    private ConditionEffectMode mode;
}
