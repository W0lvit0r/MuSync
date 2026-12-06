package org.wolvitor.enums;

public enum ValueSource {
    FLAT, ABILITY_MODIFIER, PROFICIENCY_BONUS,
    // LEVEL: the owning root's level basis (seeding spec D6); resolved by the frontend like the other non-FLAT sources.
    LEVEL
}
