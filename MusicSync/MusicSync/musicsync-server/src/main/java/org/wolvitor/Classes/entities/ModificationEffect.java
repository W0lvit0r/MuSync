package org.wolvitor.Classes.entities;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AdjustableValue;
import org.wolvitor.enums.ModificationTargetType;
import org.wolvitor.enums.ModificationType;
import org.wolvitor.enums.SenseType;
import org.wolvitor.enums.SpeedType;
import org.wolvitor.enums.ValueSource;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "modification_effects")
public class ModificationEffect extends Effect {

    @Enumerated(EnumType.STRING)
    private ModificationTargetType targetType;

    // The five fields below: exactly one is set, matching targetType --
    // enforced by ClassManagementService, not the schema (same convention
    // as Action's attack-only fields).
    @Enumerated(EnumType.STRING)
    private AdjustableValue adjustableValue;

    @ManyToOne
    @JoinColumn(name = "skill_definition_id")
    private SkillDefinition skillDefinition;

    @Enumerated(EnumType.STRING)
    private Ability savingThrowAbility;

    @Enumerated(EnumType.STRING)
    private SpeedType speedType;

    @Enumerated(EnumType.STRING)
    private SenseType senseType;

    @Enumerated(EnumType.STRING)
    private ModificationType type;

    @Enumerated(EnumType.STRING)
    private ValueSource valueSource;

    // Set iff valueSource == FLAT -- enforced by ClassManagementService.
    private Integer flatValue;

    // Set iff valueSource == ABILITY_MODIFIER -- enforced by ClassManagementService.
    @Enumerated(EnumType.STRING)
    private Ability sourceAbility;

    private String label;
}
