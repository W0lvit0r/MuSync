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
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.EXISTING_PROPERTY, property = "effectType")
@JsonSubTypes({
        @JsonSubTypes.Type(value = ModificationEffectRequestDTO.class, name = "MODIFICATION"),
        @JsonSubTypes.Type(value = ConditionEffectRequestDTO.class, name = "CONDITION"),
        @JsonSubTypes.Type(value = SpellEffectRequestDTO.class, name = "SPELL"),
})
@Getter
@Setter
@NoArgsConstructor
public abstract class EffectRequestDTO {
    private EffectType effectType;
}
