package org.wolvitor.enums;

public enum DieType {
    D4(4), D6(6), D8(8), D10(10);

    private final int sides;

    DieType(int sides) {
        this.sides = sides;
    }

    public int getSides() {
        return sides;
    }
}
