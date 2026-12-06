package org.wolvitor.dtos.Inventory;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.ArmorClassification;
import org.wolvitor.enums.ArmorType;

// Armor values of an ARMOR item. armorType/classification come from the base
// armor it was created from. ability null = NONE, maxAbilityBonus null = no cap.
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class ArmorStatsDTO {
    private Long baseArmorId;
    private ArmorType armorType;
    private ArmorClassification classification;
    private int baseAC;
    private Ability ability;
    private Integer maxAbilityBonus;
    private int flatBonus;
    private Integer strRequirement;
    private boolean stealthDisadvantage;
}
