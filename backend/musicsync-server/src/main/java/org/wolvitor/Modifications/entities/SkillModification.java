package org.wolvitor.Modifications.entities;

import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.CharacterSheet.entities.CharacterSkill;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "skill_modifications")
public class SkillModification extends Modification {

    @ManyToOne
    @JoinColumn(name = "character_skill_id")
    private CharacterSkill characterSkill;
}
