package org.wolvitor.Classes.entities;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;

// B2 / plan P1: one allowed value of a PROFICIENCY choice -- exactly one of
// proficiencyValue (an ARMOR/WEAPON/TOOL/LANGUAGE constant name) and
// skillDefinition (V37 CHECK).
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "feature_selection_values")
public class FeatureSelectionValue {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "feature_id", nullable = false)
    private Feature feature;

    @Column(name = "proficiency_value", length = 64)
    private String proficiencyValue;

    @ManyToOne
    @JoinColumn(name = "skill_definition_id")
    private SkillDefinition skillDefinition;

    public static FeatureSelectionValue value(Feature feature, String proficiencyValue) {
        FeatureSelectionValue row = new FeatureSelectionValue();
        row.setFeature(feature);
        row.setProficiencyValue(proficiencyValue);
        return row;
    }

    public static FeatureSelectionValue skill(Feature feature, SkillDefinition skill) {
        FeatureSelectionValue row = new FeatureSelectionValue();
        row.setFeature(feature);
        row.setSkillDefinition(skill);
        return row;
    }
}
