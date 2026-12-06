package org.wolvitor.enums;

// Feats D18, A9: what a pick row in the character's feats list shows.
// MISSING rows stand for picks the import couldn't fill ("— (pick missing)").
// PROFICIENCY (B2b F7): a picked skill, tool, weapon, armor or language.
public enum FeatPickValueType {
    OPTION,
    ABILITY,
    SPELL,
    PROFICIENCY,
    MISSING
}
