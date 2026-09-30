package org.wolvitor.enums;

// The wire discriminator for the three Effect DTO subtypes
// (ModificationEffectDTO, ConditionEffectDTO, SpellEffectDTO) -- see
// EffectDTO's @JsonTypeInfo. Not used by the JPA entities themselves
// (ModificationEffect/ConditionEffect/SpellEffect are each their own
// table, distinguished structurally, not by a stored discriminator
// column -- same shape as Modification's five subtypes).
public enum EffectType {
    MODIFICATION, CONDITION, SPELL, PROFICIENCY
}
