package org.wolvitor.Classes.entities;

import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Shared shape for every kind of Effect (Modification, Condition, Spell).
// @MappedSuperclass contributes these columns to each concrete subclass's
// own table rather than creating a table of its own -- see
// ModificationEffect, ConditionEffect, SpellEffect. Mirrors
// org.wolvitor.Modifications.entities.Modification's own pattern.
//
// Deliberately not `abstract`, same reasoning as Modification: lets tests
// build plain `new ModificationEffect()`-style instances directly, with no
// JPA/Spring context needed.
@MappedSuperclass
@Getter
@Setter
@NoArgsConstructor
public class Effect {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "passive_id")
    private Passive passive;
}
