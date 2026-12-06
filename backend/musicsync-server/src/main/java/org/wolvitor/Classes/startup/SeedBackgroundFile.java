package org.wolvitor.Classes.startup;

import org.wolvitor.Classes.startup.SeedFeatureParts.SeedPassive;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.SelectionType;

import java.math.BigDecimal;
import java.util.List;

// The whole content of musicsync-server/src/main/resources/seed/srd-backgrounds.json,
// written by curation/backgrounds/build-seed.mjs and applied by
// SrdBackgroundSeedApplier (Part C1). `version` goes up by one on every content
// change; SeedState ("srd-backgrounds") records the last version applied.
//
// A background's parts are flat (plan P3): GRANTED, or a CHOICE holding one
// Selection and no options. Parts have no level; the seeder stores 1.
public record SeedBackgroundFile(int version, String generatedAt, String source, List<GearItem> gearItems,
                                 List<Entry> entries) {

    // A catalogue item the book names that V9 lacks; seeded as a global
    // GENERAL_ITEM (GEAR, COMMON). Weight and value are null when the book
    // gives none.
    public record GearItem(String name, Double weight, BigDecimal value) {
    }

    // `gold` is gold pieces only (plan P1).
    public record Entry(String sourceKey, String name, boolean srd, String description, int gold,
                        List<Equipment> equipment, List<Part> parts, String curationNote) {
    }

    // One row of starting equipment: one item is fixed, several are a choice
    // of one. `items` are global catalogue item names.
    public record Equipment(int quantity, String label, List<String> items) {
    }

    public record Part(String sourceKey, String name, FeatureKind kind, String description, Selection selection,
                       List<SeedPassive> passives, String curationNote) {
    }

    // A flat PROFICIENCY choice of `picks` values. `allowedValues` holds enum
    // constant names of the category ("one type of gaming set": DICE_SET,
    // DRAGONCHESS_SET, PLAYING_CARD_SET, THREE_DRAGON_ANTE_SET); empty = any value of the category.
    public record Selection(SelectionType type, ProficiencyCategory proficiencyCategory, int picks,
                            List<String> allowedValues) {
    }
}
