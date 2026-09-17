package org.wolvitor.dtos.Inventory;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.ItemCategory;
import org.wolvitor.enums.ItemType;
import org.wolvitor.enums.Rarity;

import java.math.BigDecimal;
import java.util.Optional;

// One request shape for creating (POST) and updating (PUT) a catalog item
// (MUSYNC-211). A field that is absent from the JSON keeps its starting
// value: the base armor/weapon's value on create, the item's current value
// on update. Optional<T> fields can also be cleared: an explicit JSON null
// arrives as Optional.empty() (Jackson's jdk8 module), an absent field as a
// plain Java null. NON_NULL keeps that distinction when this class is
// serialized (tests, clients).
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CatalogItemRequestDTO {
    private String name;
    private Optional<String> description;
    // Required on create; can't change on update.
    private ItemCategory category;
    // GENERAL_ITEM only.
    private ItemType itemType;
    private Rarity rarity;
    // Gold pieces, at most 2 decimal places.
    private Optional<BigDecimal> value;
    private Optional<Double> weight;
    // Named "attunable", not "isAttunable" -- same reasoning as ActionDTO.attack.
    @JsonProperty("isAttunable")
    private Boolean attunable;
    // ARMOR only.
    private ArmorStatsRequestDTO armor;
    // WEAPON only.
    private WeaponStatsRequestDTO weapon;
}
