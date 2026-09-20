package org.wolvitor.Spells.importer;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class Open5eSpellDTO {
    private String name;
    private int level;
    private Open5eSpellSchoolDTO school;
    private String desc;
    @JsonProperty("higher_level")
    private String higherLevel;
    @JsonProperty("casting_time")
    private String castingTime;
    @JsonProperty("range_text")
    private String rangeText;
    private Integer range;
    private boolean verbal;
    private boolean somatic;
    private boolean material;
    @JsonProperty("material_specified")
    private String materialSpecified;
    private boolean ritual;
    private boolean concentration;
    private String duration;
    @JsonProperty("shape_type")
    private String shapeType;
    @JsonProperty("shape_size")
    private Integer shapeSize;
    @JsonProperty("attack_roll")
    private boolean attackRoll;
    @JsonProperty("saving_throw_ability")
    private String savingThrowAbility;
    @JsonProperty("damage_roll")
    private String damageRoll;
    @JsonProperty("damage_types")
    private List<String> damageTypes;
    @JsonProperty("casting_options")
    private List<Open5eCastingOptionDTO> castingOptions;
}
