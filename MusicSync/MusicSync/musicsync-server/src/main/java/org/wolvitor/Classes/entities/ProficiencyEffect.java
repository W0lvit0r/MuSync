package org.wolvitor.Classes.entities;

import jakarta.persistence.Column;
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
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.ProficiencyCategory;

// Derived-sheet-values D10: a passive that grants a proficiency. Exactly one
// of value (ARMOR/WEAPON/TOOL/LANGUAGE: a constant of that category's enum)
// and skillDefinition (SKILL) is set -- enforced by ActionPassiveRules, same
// convention as ModificationEffect's five slots.
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "proficiency_effects")
public class ProficiencyEffect extends Effect {

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ProficiencyCategory category;

    // Quoted: "value" is reserved in H2 (same as Modification.value).
    @Column(name = "\"value\"", length = 64)
    private String value;

    @ManyToOne
    @JoinColumn(name = "skill_definition_id")
    private SkillDefinition skillDefinition;

    // SKILL only: FULL or EXPERTISE.
    @Enumerated(EnumType.STRING)
    @Column(length = 16)
    private ProficencyLevel level;

    // D8/A11: only applies when the feature's class entry is the character's
    // first class. Only valid on class-owned features.
    @Column(name = "first_class_only", nullable = false)
    private boolean firstClassOnly;
}
