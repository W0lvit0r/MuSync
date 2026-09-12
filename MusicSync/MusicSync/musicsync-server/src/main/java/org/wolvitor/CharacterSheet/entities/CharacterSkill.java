package org.wolvitor.CharacterSheet.entities;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.ProficencyLevel;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "character_skills")
public class CharacterSkill {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "character_id")
    private Character character;

    // Deliberately no cascade -- a standard skill's SkillDefinition is a
    // shared, pre-seeded row (Task 2); it must never be persisted,
    // updated, or deleted as a side effect of saving/deleting a
    // CharacterSkill. A custom skill's brand-new SkillDefinition is saved
    // explicitly by SkillsImporter (Task 7) before being referenced here.
    @ManyToOne
    @JoinColumn(name = "skill_definition_id")
    private SkillDefinition skillDefinition;

    private Integer modifier;

    @Enumerated(EnumType.STRING)
    private ProficencyLevel proficiency;

    private boolean disadvantage;
}
