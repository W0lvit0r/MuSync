package org.wolvitor.CharacterSheet.entities;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.Spells.entities.Spell;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Table(
        name = "character_spells",
        uniqueConstraints = @UniqueConstraint(columnNames = {"character_id", "spell_id"})
)
public class CharacterSpell {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "character_id")
    private Character character;

    @ManyToOne
    @JoinColumn(name = "spell_id")
    private Spell spell;

    // Defaults true for classes that don't use spell preparation (e.g.
    // sorcerer, warlock) -- enforced by the client/caller, not by this
    // entity; no rules engine here (see design spec's Out of scope).
    private boolean prepared;

    private boolean known;
}
