package org.wolvitor.CharacterSheet.entities;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.enums.Ability;

// Feats D11: one value a character picked for one Selection of one of its
// feats -- exactly one of optionFeature, ability, spell, proficiencyValue,
// skillDefinition (V31 CHECK, widened by V39). The
// feature references are LAZY: readers match them by id against the feat
// tree they have already loaded.
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "character_feat_picks")
public class CharacterFeatPick {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "character_feat_id", nullable = false)
    private CharacterFeat characterFeat;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "selection_feature_id", nullable = false)
    private Feature selectionFeature;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "option_feature_id")
    private Feature optionFeature;

    @Enumerated(EnumType.STRING)
    @Column(length = 16)
    private Ability ability;

    @ManyToOne
    @JoinColumn(name = "spell_id")
    private Spell spell;

    // B2b F1/F7: a PROFICIENCY pick -- a language, weapon, armor or tool name.
    @Column(name = "proficiency_value", length = 64)
    private String proficiencyValue;

    // B2b F1/F7: a PROFICIENCY pick of a skill.
    @ManyToOne
    @JoinColumn(name = "skill_definition_id")
    private SkillDefinition skillDefinition;

    private CharacterFeatPick(CharacterFeat characterFeat, Feature selectionFeature) {
        this.characterFeat = characterFeat;
        this.selectionFeature = selectionFeature;
    }

    public static CharacterFeatPick option(CharacterFeat characterFeat, Feature selection, Feature option) {
        CharacterFeatPick pick = new CharacterFeatPick(characterFeat, selection);
        pick.setOptionFeature(option);
        return pick;
    }

    public static CharacterFeatPick ability(CharacterFeat characterFeat, Feature selection, Ability ability) {
        CharacterFeatPick pick = new CharacterFeatPick(characterFeat, selection);
        pick.setAbility(ability);
        return pick;
    }

    public static CharacterFeatPick spell(CharacterFeat characterFeat, Feature selection, Spell spell) {
        CharacterFeatPick pick = new CharacterFeatPick(characterFeat, selection);
        pick.setSpell(spell);
        return pick;
    }

    public static CharacterFeatPick value(CharacterFeat characterFeat, Feature selection, String proficiencyValue) {
        CharacterFeatPick pick = new CharacterFeatPick(characterFeat, selection);
        pick.setProficiencyValue(proficiencyValue);
        return pick;
    }

    public static CharacterFeatPick skill(CharacterFeat characterFeat, Feature selection, SkillDefinition skill) {
        CharacterFeatPick pick = new CharacterFeatPick(characterFeat, selection);
        pick.setSkillDefinition(skill);
        return pick;
    }
}
