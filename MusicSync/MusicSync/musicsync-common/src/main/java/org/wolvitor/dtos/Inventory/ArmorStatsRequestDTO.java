package org.wolvitor.dtos.Inventory;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.Ability;

import java.util.Optional;

// Armor part of CatalogItemRequestDTO -- same absent/null rules. ability
// null = NONE, maxAbilityBonus null = no cap.
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ArmorStatsRequestDTO {
    // Required on create. On update, a different id only swaps the reference.
    private Long baseArmorId;
    private Integer baseAC;
    private Optional<Ability> ability;
    private Optional<Integer> maxAbilityBonus;
    private Integer flatBonus;
    private Optional<Integer> strRequirement;
    private Boolean stealthDisadvantage;
}
