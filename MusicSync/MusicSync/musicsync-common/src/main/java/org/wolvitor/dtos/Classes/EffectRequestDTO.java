package org.wolvitor.dtos.Classes;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.EffectType;

// Request-side counterpart to EffectDTO -- same discriminator, no id (the
// id for edit/delete comes from the URL's {effectType}/{effectId}
// segments, not the body).
// visible = true is required: without it, Jackson consumes "effectType" as
// the type-resolution discriminator and never sets it on the deserialized
// bean, leaving getEffectType() null even though the JSON property was
// present and consumed correctly for type selection. This is the one
// non-obvious footgun in this codebase's first use of Jackson polymorphic
// typing -- keep this comment if you copy this pattern elsewhere.
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.EXISTING_PROPERTY, property = "effectType", visible = true)
@JsonSubTypes({
        @JsonSubTypes.Type(value = ModificationEffectRequestDTO.class, name = "MODIFICATION"),
        @JsonSubTypes.Type(value = ConditionEffectRequestDTO.class, name = "CONDITION"),
        @JsonSubTypes.Type(value = SpellEffectRequestDTO.class, name = "SPELL"),
        @JsonSubTypes.Type(value = ProficiencyEffectRequestDTO.class, name = "PROFICIENCY"),
})
@Getter
@Setter
@NoArgsConstructor
public abstract class EffectRequestDTO {
    private EffectType effectType;
}
