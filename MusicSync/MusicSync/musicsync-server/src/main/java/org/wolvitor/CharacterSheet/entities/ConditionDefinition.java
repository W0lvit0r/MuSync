package org.wolvitor.CharacterSheet.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.Conditions;

// Display name and rules text for one condition (MUSYNC-257). Reference data
// in the same sense as SkillDefinition: global, seeded at boot, not per
// campaign. A table rather than a constant map so per-campaign DM overrides
// stay possible without a migration -- no override exists today.
//
// Descriptions are original summaries written for this project; see
// ConditionDefinitionSeeder for details and for what changes if we ever
// switch to SRD wording instead.
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "condition_definitions")
public class ConditionDefinition {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(unique = true, nullable = false)
    private Conditions condition;

    @Column(nullable = false)
    private String label;

    @Column(nullable = false, length = 2000)
    private String description;
}
