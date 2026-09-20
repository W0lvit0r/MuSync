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
    @JsonProperty("shape_size")
    private Integer shapeSize;
    private Boolean concentration;
}
