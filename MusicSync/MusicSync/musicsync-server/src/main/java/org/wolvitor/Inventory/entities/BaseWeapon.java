package org.wolvitor.Inventory.entities;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;
import org.hibernate.annotations.Immutable;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.DamageTypes;
import org.wolvitor.enums.WeaponMastery;
import org.wolvitor.enums.WeaponProperty;
import org.wolvitor.enums.WeaponType;

import java.math.BigDecimal;
import java.util.Set;

// Global SRD reference data (MUSYNC-189), seeded by Flyway and read-only for
// everyone -- same rules as BaseArmor. martial/ranged record simple vs.
// martial and melee vs. ranged, so weapon proficiency checks can use them later.
// Properties load with one subselect for all loaded weapons (no per-row query).
@Entity
@Immutable
@Getter
@NoArgsConstructor
@Table(name = "base_weapons")
public class BaseWeapon {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "weapon_type", nullable = false, unique = true)
    private WeaponType weaponType;

    private boolean martial;

    private boolean ranged;

    // The weapon's single damage entry, same shape as Classes' Damage:
    // amount x die + flat. Blowgun is die NONE with a flat 1.
    @Enumerated(EnumType.STRING)
    @Column(name = "damage_die", nullable = false)
    private DamageDie damageDie;

    @Column(name = "damage_amount")
    private int damageAmount;

    @Column(name = "damage_flat")
    private Integer damageFlat;

    // Null = the weapon deals no damage (Net).
    @Enumerated(EnumType.STRING)
    @Column(name = "damage_type")
    private DamageTypes damageType;

    @ElementCollection(fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT)
    @CollectionTable(name = "base_weapon_properties", joinColumns = @JoinColumn(name = "base_weapon_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "property", nullable = false)
    private Set<WeaponProperty> properties;

    // Thrown and ammunition weapons only.
    @Column(name = "normal_range")
    private Integer normalRange;

    @Column(name = "long_range")
    private Integer longRange;

    // Versatile weapons only: the two-handed damage die and amount.
    @Enumerated(EnumType.STRING)
    @Column(name = "versatile_die")
    private DamageDie versatileDie;

    @Column(name = "versatile_amount")
    private Integer versatileAmount;

    private double weight;

    // Gold pieces. The column isn't called "value": that's a reserved word in H2 2.x.
    @Column(name = "value_gp", precision = 10, scale = 2)
    private BigDecimal value;

    // Null = this weapon has no mastery in the 2024 table (the Net).
    @Enumerated(EnumType.STRING)
    @Column(name = "mastery")
    private WeaponMastery mastery;

    public BaseWeapon(Long id, WeaponType weaponType, boolean martial, boolean ranged, DamageDie damageDie,
            int damageAmount, Integer damageFlat, DamageTypes damageType, Set<WeaponProperty> properties,
            Integer normalRange, Integer longRange, DamageDie versatileDie, Integer versatileAmount, double weight,
            BigDecimal value, WeaponMastery mastery) {
        this.id = id;
        this.weaponType = weaponType;
        this.martial = martial;
        this.ranged = ranged;
        this.damageDie = damageDie;
        this.damageAmount = damageAmount;
        this.damageFlat = damageFlat;
        this.damageType = damageType;
        this.properties = properties;
        this.normalRange = normalRange;
        this.longRange = longRange;
        this.versatileDie = versatileDie;
        this.versatileAmount = versatileAmount;
        this.weight = weight;
        this.value = value;
        this.mastery = mastery;
    }

    // Delegates to the 16-arg constructor with a null mastery. Exists only so
    // pre-mastery test call sites keep compiling -- new fields go in the long
    // form only, not here.
    public BaseWeapon(Long id, WeaponType weaponType, boolean martial, boolean ranged, DamageDie damageDie,
            int damageAmount, Integer damageFlat, DamageTypes damageType, Set<WeaponProperty> properties,
            Integer normalRange, Integer longRange, DamageDie versatileDie, Integer versatileAmount, double weight,
            BigDecimal value) {
        this(id, weaponType, martial, ranged, damageDie, damageAmount, damageFlat, damageType, properties,
                normalRange, longRange, versatileDie, versatileAmount, weight, value, null);
    }
}
