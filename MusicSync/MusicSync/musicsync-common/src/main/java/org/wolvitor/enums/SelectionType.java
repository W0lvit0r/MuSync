package org.wolvitor.enums;

// Seeding spec D4: every type is allowed on every FeatureRoot, except a Background's choices, which are OPTIONS or PROFICIENCY only (BackgroundService.validatePart). PROFICIENCY carries a proficiencyCategory; FEAT picks a feat. Picks for class/subclass/species selections are stored in character_picks (OPTIONS and PROFICIENCY so far).
public enum SelectionType {
    OPTIONS,
    ABILITY,
    SPELLS,
    PROFICIENCY,
    FEAT
}
