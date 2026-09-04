package org.wolvitor.common.entitites;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.ItemCategory;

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

    private String rarity;

    private Double weight;

    // Null = visible to every campaign (e.g. PotionCraft's seeded items).
    // Set = private homebrew, visible only to the campaign that created it.
    private Long campaignId;

    // Hand-written instead of relying on @AllArgsConstructor: matches the
    // 6-arg shape every existing caller already uses (PotionCraftDataSeeder,
    // several PotionCraft tests), so adding campaignId doesn't change this
    // constructor's arity and break those call sites. New code that needs a
    // campaign-scoped item calls setCampaignId(...) after construction.
    public CatalogItem(Long id, String name, String description, ItemCategory category, String rarity, Double weight) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.category = category;
        this.rarity = rarity;
        this.weight = weight;
    }
}
