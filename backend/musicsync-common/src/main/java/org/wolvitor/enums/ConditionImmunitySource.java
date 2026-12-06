package org.wolvitor.enums;

// Where a character's immunity to a condition comes from. DEFENSE is a
// DefenseEntry on the character sheet (imported from the PDF); FEATURE is a
// class Passive's ConditionEffect with mode IMMUNE. DEFENSE wins when both
// apply -- it is the character's own sheet data and the more stable of the two.
public enum ConditionImmunitySource {
    DEFENSE, FEATURE
}
