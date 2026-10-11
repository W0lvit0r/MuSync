package org.wolvitor.enums;

// How a class computes the number of spells it prepares, as an offset of its
// spellcasting ability modifier: the full class level, half of it rounded
// down (Paladin), half rounded up (Artificer), or NONE for a class that reads
// the number from its table (or does not cast).
public enum PreparedFormula {
    NONE, LEVEL, HALF_DOWN, HALF_UP
}
