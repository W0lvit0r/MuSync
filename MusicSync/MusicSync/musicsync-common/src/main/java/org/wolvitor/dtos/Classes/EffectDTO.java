package org.wolvitor.dtos.Classes;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.EffectType;

// Abstract base for the three Effect wire shapes (ModificationEffectDTO,
// ConditionEffectDTO, SpellEffectDTO). No polymorphic-JSON precedent
// existed anywhere in this codebase before this DTO -- Modification's own
// DTO is flat with no discriminator (its 5 subtypes are implied by where
// in the response tree they sit, not by a type field), and Action's
// attack/non-attack duality is handled by omitting fields, not subtyping.
// PassiveDTO.effects is a genuinely mixed-type list, so this sets new
// precedent using the epic's own suggested option: a plain "effectType"
// discriminator field plus Jackson polymorphic typing.
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.EXISTING_PROPERTY, property = "effectType")
@JsonSubTypes({
        @JsonSubTypes.Type(value = ModificationEffectDTO.class, name = "MODIFICATION"),
        @JsonSubTypes.Type(value = ConditionEffectDTO.class, name = "CONDITION"),
        @JsonSubTypes.Type(value = SpellEffectDTO.class, name = "SPELL"),
})
@Getter
@Setter
@NoArgsConstructor
public abstract class EffectDTO {
    private Long id;
    private EffectType effectType;
}
