package org.wolvitor.Inventory.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.ArmorClassification;
import org.wolvitor.enums.ArmorType;

import java.math.BigDecimal;

// Global SRD reference data (MUSYNC-189), seeded by Flyway and read-only for
// everyone: there are no write endpoints, and @Immutable makes Hibernate
// ignore updates. Armor items copy these values once when they are created.
@Entity
@Immutable
@Getter
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "base_armors")
public class BaseArmor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "armor_type", nullable = false, unique = true)
    private ArmorType armorType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ArmorClassification classification;

    @Column(name = "base_ac")
    private int baseAc;

    // Null = NONE: the armor adds no ability modifier (heavy armor).
    @Enumerated(EnumType.STRING)
    private Ability ability;

    // Null = no cap. Irrelevant when ability is null.
    @Column(name = "max_ability_bonus")
    private Integer maxAbilityBonus;

    @Column(name = "flat_bonus")
    private int flatBonus;

    @Column(name = "str_requirement")
    private Integer strRequirement;

    // Named without an "is" prefix -- see Action.attack for the Lombok/Jackson footgun.
    @Column(name = "stealth_disadvantage")
    private boolean stealthDisadvantage;

    private double weight;

    // Gold pieces. The column isn't called "value": that's a reserved word in H2 2.x.
    @Column(name = "value_gp", precision = 10, scale = 2)
    private BigDecimal value;
}
