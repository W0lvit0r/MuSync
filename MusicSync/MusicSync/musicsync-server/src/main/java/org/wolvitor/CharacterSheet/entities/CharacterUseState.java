package org.wolvitor.CharacterSheet.entities;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.SpellEffect;

// E2 sheet parity: spent uses per character. One row per counter:
// a Feature's shared pool, or a LIMITED SpellEffect's own uses; feat-owned
// counters carry characterFeat so a repeatable feat's copies stay apart
// (the parked feats-epic defect).
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "character_use_state")
public class CharacterUseState {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "character_id", nullable = false)
    private Character character;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "feature_id")
    private Feature feature;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "spell_effect_id")
    private SpellEffect spellEffect;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "character_feat_id")
    private CharacterFeat characterFeat;

    // B3a S12: the counter of a picked spell; then feature and spellEffect are null.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "character_pick_id")
    private CharacterPick characterPick;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "character_feat_pick_id")
    private CharacterFeatPick characterFeatPick;

    @Column(name = "used", nullable = false)
    private int used;

    // Hand-written rather than @AllArgsConstructor: keeps the six-argument shape
    // existing callers use; the pick owners are set with setters.
    public CharacterUseState(Long id, Character character, Feature feature, SpellEffect spellEffect,
                             CharacterFeat characterFeat, int used) {
        this.id = id;
        this.character = character;
        this.feature = feature;
        this.spellEffect = spellEffect;
        this.characterFeat = characterFeat;
        this.used = used;
    }
}
