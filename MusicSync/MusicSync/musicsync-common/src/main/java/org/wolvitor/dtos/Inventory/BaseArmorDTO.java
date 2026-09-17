package org.wolvitor.dtos.Inventory;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.ArmorClassification;
import org.wolvitor.enums.ArmorType;

import java.math.BigDecimal;

// ability null = NONE, maxAbilityBonus null = no cap, value in gold pieces.
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class BaseArmorDTO {
    private Long id;
    private ArmorType armorType;
    // D&D Beyond display name, e.g. "Studded Leather".
    private String name;
    private ArmorClassification classification;
    private int baseAC;
    private Ability ability;
    private Integer maxAbilityBonus;
    private int flatBonus;
    private Integer strRequirement;
    private boolean stealthDisadvantage;
    private double weight;
    private BigDecimal value;
}
