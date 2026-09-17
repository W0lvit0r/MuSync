package org.wolvitor.common.entitites;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;
import org.wolvitor.Classes.entities.Action;
import org.wolvitor.Classes.entities.Passive;
import org.wolvitor.Inventory.entities.ItemArmorStats;
import org.wolvitor.Inventory.entities.ItemWeaponStats;
import org.wolvitor.enums.ItemCategory;
import org.wolvitor.enums.ItemType;
import org.wolvitor.enums.Rarity;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "catalog_items")
public class CatalogItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;

    // TEXT: magic item descriptions easily exceed 255 characters.
    @Column(columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    private ItemCategory category;

    // Only set for GENERAL_ITEM (MUSYNC-188); armor and weapons are
    // sub-classified by their base armor/weapon instead.
    @Enumerated(EnumType.STRING)
    private ItemType itemType;

    @Enumerated(EnumType.STRING)
    private Rarity rarity;

    private Double weight;

    // Gold pieces, 2 decimal places (1 cp = 0.01). The column isn't called
    // "value": that's a reserved word in H2 2.x.
    @Column(name = "value_gp", precision = 10, scale = 2)
    private BigDecimal value;

    // Named without an "is" prefix (see Action.attack); the wire name is
    // "isAttunable". Whether a character is attuned lives on the inventory
    // entry -- catalog items are shared definitions.
    private boolean attunable;

    // Null = visible to every campaign (e.g. PotionCraft's seeded items).
    // Set = private homebrew, visible only to the campaign that created it.
    private Long campaignId;

    // Set for ARMOR / WEAPON items respectively, never for GENERAL_ITEM
    // (CatalogItemValidator). Both share this item's primary key; use the
    // setters below, which also set the back-reference.
    @OneToOne(mappedBy = "catalogItem", cascade = CascadeType.ALL, orphanRemoval = true)
    @Setter(AccessLevel.NONE)
    private ItemArmorStats armorStats;

    @OneToOne(mappedBy = "catalogItem", cascade = CascadeType.ALL, orphanRemoval = true)
    @Setter(AccessLevel.NONE)
    private ItemWeaponStats weaponStats;

    // Actions and Passives this item grants (MUSYNC-192), each flagged
    // whether it needs attunement. Loaded with one subselect per list for all
    // loaded items, so listing the catalog doesn't query per item.
    @OneToMany(mappedBy = "catalogItem", cascade = CascadeType.ALL, orphanRemoval = true)
    @Fetch(FetchMode.SUBSELECT)
    private List<Action> actions = new ArrayList<>();

    @OneToMany(mappedBy = "catalogItem", cascade = CascadeType.ALL, orphanRemoval = true)
    @Fetch(FetchMode.SUBSELECT)
    private List<Passive> passives = new ArrayList<>();

    // Hand-written instead of relying on @AllArgsConstructor: keeps the 6-arg
    // shape the seeders and many PotionCraft/Inventory tests use. Every item
    // built this way is a GENERAL_ITEM; campaign-scoped items call
    // setCampaignId(...) after construction.
    public CatalogItem(Long id, String name, String description, ItemType itemType, Rarity rarity, Double weight) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.category = ItemCategory.GENERAL_ITEM;
        this.itemType = itemType;
        this.rarity = rarity;
        this.weight = weight;
    }

    // Stats share the item's primary key (@MapsId): a replacement row would
    // collide with the still-present old one at flush time, since the old
    // row can only disappear via orphan removal once it stops being
    // referenced -- it can't be swapped for a new row with the same id in
    // the same flush. No path in this epic replaces a stats object (updates
    // change fields and swap only the base reference; the category can't
    // change), so setting a *different* non-null instance over an existing
    // one fails loudly. Setting the same instance again, setting the first
    // one, and clearing it to null all stay allowed.
    public void setArmorStats(ItemArmorStats armorStats) {
        if (this.armorStats != null && armorStats != null && this.armorStats != armorStats) {
            throw new IllegalStateException("an item's armor stats are created once; change their fields instead");
        }
        ItemArmorStats old = this.armorStats;
        this.armorStats = armorStats;
        if (armorStats != null) {
            armorStats.setCatalogItem(this);
        } else if (old != null) {
            old.setCatalogItem(null);
        }
    }

    public void setWeaponStats(ItemWeaponStats weaponStats) {
        if (this.weaponStats != null && weaponStats != null && this.weaponStats != weaponStats) {
            throw new IllegalStateException("an item's weapon stats are created once; change their fields instead");
        }
        ItemWeaponStats old = this.weaponStats;
        this.weaponStats = weaponStats;
        if (weaponStats != null) {
            weaponStats.setCatalogItem(this);
        } else if (old != null) {
            old.setCatalogItem(null);
        }
    }
}
