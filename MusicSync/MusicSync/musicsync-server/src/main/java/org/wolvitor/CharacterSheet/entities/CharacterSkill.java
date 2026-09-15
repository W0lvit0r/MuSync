package org.wolvitor.CharacterSheet.entities;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.Modifications.entities.SkillModification;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.ProficencyLevel;

import java.util.ArrayList;
import java.util.List;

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

    // Seeded at import (MUSYNC-145), changeable later per character --
    // deliberately distinct from SkillDefinition.mainAbility, which is
    // just this skill's standard/default governing ability, shared by
    // every character. No persisted modifier value any more; the final
    // number is always calculated (see SkillCalculator).
    @Enumerated(EnumType.STRING)
    private Ability governingAbility;

    @OneToMany(mappedBy = "characterSkill", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<SkillModification> modifications = new ArrayList<>();
}
