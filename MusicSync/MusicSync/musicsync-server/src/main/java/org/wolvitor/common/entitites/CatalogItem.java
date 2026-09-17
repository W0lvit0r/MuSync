package org.wolvitor.common.entitites;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.ItemCategory;
import org.wolvitor.enums.ItemType;
import org.wolvitor.enums.Rarity;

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

    // Null = visible to every campaign (e.g. PotionCraft's seeded items).
    // Set = private homebrew, visible only to the campaign that created it.
    private Long campaignId;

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
}
