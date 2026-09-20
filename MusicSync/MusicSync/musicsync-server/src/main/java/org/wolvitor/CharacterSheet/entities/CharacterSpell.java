package org.wolvitor.CharacterSheet.entities;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.Spells.entities.Spell;

import java.time.Instant;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(
        name = "character_spells",
        // Widened from (character_id, spell_id): a Cleric/Wizard may
        // legitimately prepare the same spell through both classes, as
        // two rows with two DCs counting against two budgets. The
        // frontend warns before creating the second row; the backend
        // permits it.
        uniqueConstraints = @UniqueConstraint(
                columnNames = {"character_id", "spell_id", "character_class_id"})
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

    // Which of the character's class entries this spell was prepared
    // through. Nullable: rows that predate this column keep a null, and a
    // null renders with no DC or ToHit rather than a guessed one.
    @ManyToOne
    @JoinColumn(name = "character_class_id")
    private Class characterClass;

    // Who last changed this row and when, or null for a row nobody has
    // touched since these columns existed. Written only by
    // CharacterSpellService's write routes (Task 2). Deliberately a bare
    // user id rather than a @ManyToOne User: deleting a user must not
    // cascade into deleting a player's prepared spell, and this is a
    // historical fact rather than a live reference.
    private Long lastModifiedBy;
    private Instant lastModifiedAt;

    // Hand-written rather than @AllArgsConstructor: the previous all-args
    // constructor's 5-arg shape is relied on by existing callers and tests
    // (CharacterSpellService, CharacterSpellRepositoryTest,
    // CharacterSpellServiceTest) -- widening it would break every one of
    // them. characterClass is set with a setter instead. Same pattern as
    // CharacterClass.java/Spell.java.
    public CharacterSpell(Long id, Character character, Spell spell, boolean prepared, boolean known) {
        this.id = id;
        this.character = character;
        this.spell = spell;
        this.prepared = prepared;
        this.known = known;
    }
}
