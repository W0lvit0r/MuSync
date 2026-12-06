package org.wolvitor.dtos.CharacterSheet;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.ConditionImmunitySource;
import org.wolvitor.enums.ConditionSource;
import org.wolvitor.enums.Conditions;

// One row per condition in the character's Conditions view (MUSYNC-257).
// Every condition gets a row, applied or not, so the frontend never needs its
// own copy of the vocabulary. EXHAUSTION is never one of them.
//
// The nullable fields are only meaningful alongside their flag: source and the
// three source* fields are null exactly when applied is false, and immuneSource
// is null exactly when immune is false. sourceFeature*/sourceClassName are also
// null for a MANUAL row.
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CharacterConditionDTO {

    private Conditions condition;
    private boolean applied;
    private ConditionSource source;
    private Long sourceFeatureId;
    private String sourceFeatureName;
    private String sourceClassName;
    private boolean immune;
    private ConditionImmunitySource immuneSource;
}
