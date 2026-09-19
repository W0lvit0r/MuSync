package org.wolvitor.enums;

// Why a condition is applied to a character. MANUAL is a row in
// character_conditions (someone toggled it); FEATURE is granted by a class
// Feature's Passive and cannot be unapplied by hand. FEATURE wins when both
// are true -- see CharacterConditionService.
public enum ConditionSource {
    MANUAL, FEATURE
}
