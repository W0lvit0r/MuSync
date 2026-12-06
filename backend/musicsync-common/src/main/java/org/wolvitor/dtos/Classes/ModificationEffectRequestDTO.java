package org.wolvitor.dtos.Classes;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AdjustableValue;
import org.wolvitor.enums.ModificationTargetType;
import org.wolvitor.enums.ModificationType;
import org.wolvitor.enums.SenseType;
import org.wolvitor.enums.SpeedType;
import org.wolvitor.enums.ValueSource;

@Getter
@Setter
@NoArgsConstructor
public class ModificationEffectRequestDTO extends EffectRequestDTO {
    private ModificationTargetType targetType;
    private AdjustableValue adjustableValue;
    private Long skillDefinitionId;
    private Ability savingThrowAbility;
    private SpeedType speedType;
    private SenseType senseType;
    private ModificationType type;
    private ValueSource valueSource;
    private Integer flatValue;
    private Ability sourceAbility;
    private String label;
}
