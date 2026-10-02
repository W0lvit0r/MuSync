package org.wolvitor.enums;

public enum AdjustableValue {
    STRENGTH, DEXTERITY, CONSTITUTION, INTELLIGENCE, WISDOM, CHARISMA, ARMOR_CLASS, INITIATIVE,
    // Derived-sheet-values A3: slots for import adjustments and manual corrections.
    PROFICIENCY_BONUS, MAX_HP, PASSIVE_PERCEPTION, PASSIVE_INSIGHT, PASSIVE_INVESTIGATION;

    // The slot of an ability's score.
    public static AdjustableValue ofScore(Ability ability) {
        return switch (ability) {
            case STR -> STRENGTH;
            case DEX -> DEXTERITY;
            case CON -> CONSTITUTION;
            case INT -> INTELLIGENCE;
            case WIS -> WISDOM;
            case CHA -> CHARISMA;
        };
    }
}
