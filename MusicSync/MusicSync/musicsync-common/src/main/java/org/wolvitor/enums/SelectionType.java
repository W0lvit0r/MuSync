package org.wolvitor.enums;

// Seeding spec D4: every type is allowed on every FeatureRoot. PROFICIENCY carries a proficiencyCategory; FEAT picks a feat. Picks for class/subclass/species selections are stored in character_picks (OPTIONS and PROFICIENCY so far).
public enum SelectionType {
    OPTIONS,
    ABILITY,
    SPELLS,
    PROFICIENCY,
    FEAT
}
