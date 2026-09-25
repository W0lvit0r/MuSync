package org.wolvitor.Classes.entities;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.DamageTypes;
import org.wolvitor.enums.ValueSource;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "damages")
public class Damage implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Exactly one of action / spell is set -- the same dual-owner shape
    // Action and Passive already use for feature vs catalogItem
    // (MUSYNC-220). Enforced in the service layer via
    // hasExactlyOneOwner(), with a DB check constraint as a safety net.
    @ManyToOne
    @JoinColumn(name = "action_id")
    private Action action;

    @ManyToOne
    @JoinColumn(name = "spell_id")
    private Spell spell;

    @Enumerated(EnumType.STRING)
    private DamageDie die;

    private int amount;

    private Integer baseDamage;

    @Enumerated(EnumType.STRING)
    private DamageTypes damageType;

    // FLAT means "baseDamage is the literal number". ABILITY_MODIFIER and
    // PROFICIENCY_BONUS mean the number is resolved per character at read
    // time -- this is how the spec's "list of bonus damages" is expressed,
    // as extra Damage rows rather than a nested structure. Defaults to
    // FLAT so every pre-existing weapon and feature row keeps its meaning.
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ValueSource valueSource = ValueSource.FLAT;

    // Which modifier, when valueSource == ABILITY_MODIFIER. Null otherwise.
    @Enumerated(EnumType.STRING)
    private Ability abilityRef;

    // "Quantity of casts": Scorching Ray's rays, Eldritch Blast's beams.
    // The whole damage expression repeats this many times.
    @Column(nullable = false)
    private Integer castQuantity = 1;

    // Seeding spec D7: per-class-level damage steps, carry-forward like
    // spell_upcast_rows.
    @OneToMany(mappedBy = "damage", cascade = CascadeType.ALL, orphanRemoval = true)
    @Fetch(FetchMode.SUBSELECT)
    @OrderBy("classLevel ASC")
    private List<DamageScalingRow> scalingRows = new ArrayList<>();

    // Hand-written rather than @AllArgsConstructor: the previous all-args
    // constructor's 6-arg shape is relied on by existing callers and
    // tests, and widening it would break every one of them. New fields
    // are set with setters.
    public Damage(Long id, Action action, DamageDie die, int amount, Integer baseDamage, DamageTypes damageType) {
        this.id = id;
        this.action = action;
        this.die = die;
        this.amount = amount;
        this.baseDamage = baseDamage;
        this.damageType = damageType;
    }

    public boolean hasExactlyOneOwner() {
        return (action == null) != (spell == null);
    }
}
