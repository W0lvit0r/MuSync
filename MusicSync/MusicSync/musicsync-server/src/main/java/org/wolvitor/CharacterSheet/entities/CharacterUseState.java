package org.wolvitor.CharacterSheet.entities;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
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
@AllArgsConstructor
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

    @Column(name = "used", nullable = false)
    private int used;
}
