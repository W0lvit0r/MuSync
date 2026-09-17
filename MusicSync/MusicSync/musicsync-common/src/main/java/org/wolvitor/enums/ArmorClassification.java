package org.wolvitor.enums;

// Light/medium/heavy armor or a shield (MUSYNC-188) -- which armor
// proficiency a character needs to wear it.
public enum ArmorClassification {
    LIGHT(ArmorProficiency.LIGHT_ARMOR),
    MEDIUM(ArmorProficiency.MEDIUM_ARMOR),
    HEAVY(ArmorProficiency.HEAVY_ARMOR),
    SHIELD(ArmorProficiency.SHIELDS);

    private final ArmorProficiency proficiency;

    ArmorClassification(ArmorProficiency proficiency) {
        this.proficiency = proficiency;
    }

    public ArmorProficiency toProficiency() {
        return proficiency;
    }
}
