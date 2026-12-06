package org.wolvitor.dtos.Inventory;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.WeaponMastery;
import org.wolvitor.enums.WeaponProperty;

import java.util.List;
import java.util.Optional;

// Weapon part of CatalogItemRequestDTO -- same absent/null rules. A present
// properties or damages list replaces the whole list.
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class WeaponStatsRequestDTO {
    // Required on create. On update, a different id only swaps the reference.
    private Long baseWeaponId;
    private Ability attackAbility;
    private Integer attackModifier;
    private List<WeaponProperty> properties;
    private Optional<Integer> normalRange;
    private Optional<Integer> longRange;
    private Optional<DamageDie> versatileDie;
    private Optional<Integer> versatileAmount;
    // Clearable: absent keeps, Optional.empty() clears, a value overrides.
    private Optional<WeaponMastery> mastery;
    private List<WeaponDamageDTO> damages;
}
