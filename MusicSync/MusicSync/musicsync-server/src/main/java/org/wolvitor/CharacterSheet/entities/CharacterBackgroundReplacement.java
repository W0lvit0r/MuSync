package org.wolvitor.CharacterSheet.entities;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Part C2 P4: a proficiency the character took in place of a background
// proficiency it already had from another source. One replaced and one
// replacement of the same kind, skill or tool (V43 CHECK). Counts while the
// background is linked.
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "character_background_replacements")
public class CharacterBackgroundReplacement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "character_id", nullable = false)
    private Character character;

    @ManyToOne
    @JoinColumn(name = "replaced_skill_id")
    private SkillDefinition replacedSkill;

    @Column(name = "replaced_tool", length = 64)
    private String replacedTool;

    @ManyToOne
    @JoinColumn(name = "replacement_skill_id")
    private SkillDefinition replacementSkill;

    @Column(name = "replacement_tool", length = 64)
    private String replacementTool;
}
