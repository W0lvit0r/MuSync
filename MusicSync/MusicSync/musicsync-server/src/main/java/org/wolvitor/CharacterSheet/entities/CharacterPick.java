package org.wolvitor.CharacterSheet.entities;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.enums.Ability;

// Character creation B1: one value a character picked for one choice of its
// class, subclass or species -- exactly one of optionFeature,
// proficiencyValue, skillDefinition, ability, spell (V37/V38/V40 CHECK). The feature
// and spell references are LAZY: readers match them by id against the trees they
// already loaded.
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "character_picks")
public class CharacterPick {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "character_id", nullable = false)
    private Character character;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "selection_feature_id", nullable = false)
    private Feature selectionFeature;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "option_feature_id")
    private Feature optionFeature;

    @Column(name = "proficiency_value", length = 64)
    private String proficiencyValue;

    @ManyToOne
    @JoinColumn(name = "skill_definition_id")
    private SkillDefinition skillDefinition;

    @Enumerated(EnumType.STRING)
    @Column(length = 16)
    private Ability ability;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "spell_id")
    private Spell spell;

    private CharacterPick(Character character, Feature selectionFeature) {
        this.character = character;
        this.selectionFeature = selectionFeature;
    }

    public static CharacterPick option(Character character, Feature selection, Feature option) {
        CharacterPick pick = new CharacterPick(character, selection);
        pick.setOptionFeature(option);
        return pick;
    }

    public static CharacterPick value(Character character, Feature selection, String proficiencyValue) {
        CharacterPick pick = new CharacterPick(character, selection);
        pick.setProficiencyValue(proficiencyValue);
        return pick;
    }

    public static CharacterPick skill(Character character, Feature selection, SkillDefinition skill) {
        CharacterPick pick = new CharacterPick(character, selection);
        pick.setSkillDefinition(skill);
        return pick;
    }

    public static CharacterPick ability(Character character, Feature selection, Ability ability) {
        CharacterPick pick = new CharacterPick(character, selection);
        pick.setAbility(ability);
        return pick;
    }

    public static CharacterPick spell(Character character, Feature selection, Spell spell) {
        CharacterPick pick = new CharacterPick(character, selection);
        pick.setSpell(spell);
        return pick;
    }
}
