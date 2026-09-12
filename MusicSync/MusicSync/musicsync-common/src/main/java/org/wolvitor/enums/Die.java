package org.wolvitor.enums;

// A separate enum from the existing DieType (used by a different feature)
// per MUSYNC-97's explicit ask for its own "Die" enum. Covers the full
// D&D die range, not just the hit-die values ClassDefinition happens to
// use (D6/D8/D10/D12), since nothing scopes this to hit dice only.
public enum Die {
    D4(4), D6(6), D8(8), D10(10), D12(12), D20(20);

    private final int sides;

    Die(int sides) {
        this.sides = sides;
    }

    public int getSides() {
        return sides;
    }
}
