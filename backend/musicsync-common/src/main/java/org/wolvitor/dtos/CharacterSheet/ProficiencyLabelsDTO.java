package org.wolvitor.dtos.CharacterSheet;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.Map;

// MUSYNC-250: static reference data, not character state -- the enum
// constant a character payload carries (HEAVY_ARMOR) mapped to the PHB
// display string the enum already declares ("Heavy Armor"). Keyed by the
// constant name rather than the enum itself so it serializes as a plain
// JSON object the frontend can index straight into.
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ProficiencyLabelsDTO {
    private Map<String, String> armorProficiencies;
    private Map<String, String> weaponProficiencies;
    private Map<String, String> toolProficiencies;
    private Map<String, String> languages;
}
