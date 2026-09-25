package org.wolvitor.enums;

// Feats D9: which enum a PROFICIENCY prerequisite's value comes from --
// ArmorProficiency, WeaponProficiency or ToolProficiency.
// SKILL and LANGUAGE exist for PROFICIENCY Selections only (seeding spec D4); feat prerequisites keep using ARMOR/WEAPON/TOOL.
public enum ProficiencyCategory {
    ARMOR,
    WEAPON,
    TOOL,
    SKILL,
    LANGUAGE
}
