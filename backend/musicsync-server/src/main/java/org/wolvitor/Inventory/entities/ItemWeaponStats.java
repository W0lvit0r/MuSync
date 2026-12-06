package org.wolvitor.Inventory.entities;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.WeaponMastery;
import org.wolvitor.enums.WeaponProperty;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

// Weapon values of a WEAPON catalog item (MUSYNC-210). Shares the item's
// primary key; copied from baseWeapon once, no live link. The collections
// are loaded eagerly with one subselect per collection for every loaded
// item, so listing the catalog doesn't query per item.
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "item_weapon_stats")
public class ItemWeaponStats {

    @Id
    @Column(name = "catalog_item_id")
    private Long id;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "catalog_item_id")
    private CatalogItem catalogItem;

    @ManyToOne(optional = false)
    @JoinColumn(name = "base_weapon_id", nullable = false)
    private BaseWeapon baseWeapon;

    @Enumerated(EnumType.STRING)
    @Column(name = "attack_ability", nullable = false)
    private Ability attackAbility;

    // Stored only; the ToHit calculation decides later how it is applied.
    @Column(name = "attack_modifier")
    private int attackModifier;

    @ElementCollection(fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT)
    @CollectionTable(name = "item_weapon_properties", joinColumns = @JoinColumn(name = "catalog_item_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "property", nullable = false)
    private Set<WeaponProperty> properties = new HashSet<>();

    @Column(name = "normal_range")
    private Integer normalRange;

    @Column(name = "long_range")
    private Integer longRange;

    // Stored and displayed only -- no second attack Action (deferred).
    @Enumerated(EnumType.STRING)
    @Column(name = "versatile_die")
    private DamageDie versatileDie;

    @Column(name = "versatile_amount")
    private Integer versatileAmount;

    // Copied from the base weapon on create; a homebrew item may override
    // or clear it. Null is normal.
    @Enumerated(EnumType.STRING)
    @Column(name = "mastery")
    private WeaponMastery mastery;

    // At most two, enforced by CatalogItemValidator.
    @ElementCollection(fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT)
    @CollectionTable(name = "item_weapon_damages", joinColumns = @JoinColumn(name = "catalog_item_id"))
    @OrderColumn(name = "position")
    private List<WeaponDamage> damages = new ArrayList<>();
}
