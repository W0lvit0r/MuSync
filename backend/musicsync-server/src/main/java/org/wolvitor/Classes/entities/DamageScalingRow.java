package org.wolvitor.Classes.entities;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.DamageDie;

// One class level's worth of change to a Damage's scaling (seeding spec D7).
// Rows CARRY FORWARD like SpellUpcastRow; a null column means UNCHANGED,
// inheriting from the base Damage or the last row that set it -- never zero.
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "damage_scaling_rows",
        uniqueConstraints = @UniqueConstraint(columnNames = {"damage_id", "class_level"}))
public class DamageScalingRow {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "damage_id")
    private Damage damage;

    @Column(name = "class_level", nullable = false)
    private int classLevel;

    private Integer amount;

    @Enumerated(EnumType.STRING)
    private DamageDie die;

    @Column(name = "flat_damage")
    private Integer flatDamage;
}
