package org.wolvitor.Inventory.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.enums.Ability;

// Armor values of an ARMOR catalog item (MUSYNC-210). Shares the item's
// primary key. The values were copied from baseArmor when the item was
// created; there is no live link -- changing a base never changes items.
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "item_armor_stats")
public class ItemArmorStats {

    @Id
    @Column(name = "catalog_item_id")
    private Long id;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "catalog_item_id")
    private CatalogItem catalogItem;

    @ManyToOne(optional = false)
    @JoinColumn(name = "base_armor_id", nullable = false)
    private BaseArmor baseArmor;

    @Column(name = "base_ac")
    private int baseAc;

    // Null = NONE: the armor adds no ability modifier.
    @Enumerated(EnumType.STRING)
    private Ability ability;

    // Null = no cap. Always null when ability is null.
    @Column(name = "max_ability_bonus")
    private Integer maxAbilityBonus;

    @Column(name = "flat_bonus")
    private int flatBonus;

    @Column(name = "str_requirement")
    private Integer strRequirement;

    @Column(name = "stealth_disadvantage")
    private boolean stealthDisadvantage;
}
