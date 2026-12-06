package org.wolvitor.dtos.common;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.dtos.Classes.ActionDTO;
import org.wolvitor.dtos.Classes.PassiveDTO;
import org.wolvitor.dtos.Inventory.ArmorStatsDTO;
import org.wolvitor.dtos.Inventory.WeaponStatsDTO;
import org.wolvitor.enums.ItemCategory;
import org.wolvitor.enums.ItemType;
import org.wolvitor.enums.Rarity;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
public class CatalogItemDTO {
    private Long id;

    private String name;

    private String description;

    private ItemCategory category;

    // Only set for GENERAL_ITEM.
    private ItemType itemType;

    private Rarity rarity;

    private Double weight;

    private Long campaignId;

    // Gold pieces.
    private BigDecimal value;

    // Named "attunable", not "isAttunable" -- same reasoning as
    // ActionDTO.attack; @JsonProperty pins the wire name.
    @JsonProperty("isAttunable")
    private boolean attunable;

    // Set only for ARMOR items.
    private ArmorStatsDTO armor;

    // Set only for WEAPON items.
    private WeaponStatsDTO weapon;

    // Actions/Passives this item grants; each says whether it needs attunement.
    private List<ActionDTO> actions = new ArrayList<>();

    private List<PassiveDTO> passives = new ArrayList<>();

    // Same rationale as CatalogItem's constructor: the 6-arg shape existing
    // tests use; always a GENERAL_ITEM.
    public CatalogItemDTO(Long id, String name, String description, ItemType itemType, Rarity rarity, Double weight) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.category = ItemCategory.GENERAL_ITEM;
        this.itemType = itemType;
        this.rarity = rarity;
        this.weight = weight;
    }
}
