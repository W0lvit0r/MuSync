package org.wolvitor.Spells.importer;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class Open5eCastingOptionDTO {
    // "default", "slot_level_N", "player_level_N" or "ritual".
    private String type;
    @JsonProperty("damage_roll")
    private String damageRoll;
    @JsonProperty("target_count")
    private Integer targetCount;
    // Free text, same shape as the base spell's own `duration` field (e.g.
    // "1 hour") -- parsed with the same Open5eSpellRangeDurationParser so a
    // casting option's duration reads identically to a base spell's. Blank
    // when this option doesn't change duration.
    private String duration;
    @JsonProperty("shape_size")
    private Integer shapeSize;
    private Boolean concentration;
}
