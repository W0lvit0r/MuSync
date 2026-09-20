package org.wolvitor.Spells.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.DurationUnit;

// One level's worth of changes to a spell.
//
// Two semantics the whole feature rests on:
//   1. Rows CARRY FORWARD -- a row at level 5 applies from 5 until a
//      later row supersedes it. That is what lets a threshold case
//      ("1 minute at 1, 1 hour from 3, 1 day from 5") be three rows
//      rather than its own rule type.
//   2. A null column means UNCHANGED, inheriting from the base spell or
//      from the last row that set it. A null is never zero -- which is
//      why every numeric column here is a boxed type, never a primitive.
//
// `level` is a slot level for a levelled spell and a CHARACTER level for a
// cantrip. The key is disambiguated by the owning spell's own level
// (level == 0 means cantrip), so no discriminator column is needed.
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(
        name = "spell_upcast_rows",
        uniqueConstraints = @UniqueConstraint(columnNames = {"spell_id", "level"})
)
public class SpellUpcastRow {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "spell_id")
    private Spell spell;

    @Column(name = "level", nullable = false)
    private int level;

    private Integer dieAmount;

    @Enumerated(EnumType.STRING)
    private DamageDie dieType;

    private Integer flatDamage;

    private Integer quantityOfCasts;

    private Integer targetCount;

    private Integer duration;

    @Enumerated(EnumType.STRING)
    private DurationUnit durationUnit;

    private Integer areaSize;

    private Boolean concentration;
}
