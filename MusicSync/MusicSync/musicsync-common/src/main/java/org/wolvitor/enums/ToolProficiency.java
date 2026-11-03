package org.wolvitor.enums;

import java.util.Arrays;
import java.util.Optional;

// displayName is the exact PHB-style string D&D Beyond writes into the
// ProficienciesLang PDF blob's === TOOLS === section (confirmed against
// real exports). HERBALISM_KIT was added after a real sample (Gordon
// Tumbleweed's PDF) turned up a "Herbalism Kit" entry MUSYNC-118's original
// 31-value list didn't cover; Disguise Kit, Forgery Kit and Poisoner's Kit
// (the other standard PHB "other" tools) are now present too (derived-sheet-values A9).
// The two vehicle kinds and the Dragonchess / Three-Dragon Ante sets came
// with the PHB backgrounds (V45); the gaming-set names match V9's items, and
// fromDisplayName is case-insensitive, so "Vehicles (land)" matches too.
public enum ToolProficiency {
    ALCHEMISTS_SUPPLIES("Alchemist's Supplies"),
    BREWERS_SUPPLIES("Brewer's Supplies"),
    CALLIGRAPHERS_SUPPLIES("Calligrapher's Supplies"),
    CARPENTERS_TOOLS("Carpenter's Tools"),
    CARTOGRAPHERS_TOOLS("Cartographer's Tools"),
    COBBLERS_TOOLS("Cobbler's Tools"),
    COOKS_UTENSILS("Cook's Utensils"),
    GLASSBLOWERS_TOOLS("Glassblower's Tools"),
    JEWELERS_TOOLS("Jeweler's Tools"),
    LEATHERWORKERS_TOOLS("Leatherworker's Tools"),
    MASONS_TOOLS("Mason's Tools"),
    PAINTERS_SUPPLIES("Painter's Supplies"),
    POTTERS_TOOLS("Potter's Tools"),
    SMITHS_TOOLS("Smith's Tools"),
    TINKERS_TOOLS("Tinker's Tools"),
    WEAVERS_TOOLS("Weaver's Tools"),
    WOODCARVERS_TOOLS("Woodcarver's Tools"),
    DICE_SET("Dice Set"),
    PLAYING_CARD_SET("Playing Card Set"),
    BAGPIPES("Bagpipes"),
    DRUM("Drum"),
    DULCIMER("Dulcimer"),
    FLUTE("Flute"),
    LUTE("Lute"),
    LYRE("Lyre"),
    HORN("Horn"),
    PAN_FLUTE("Pan Flute"),
    SHAWM("Shawm"),
    VIOL("Viol"),
    NAVIGATORS_TOOLS("Navigator's Tools"),
    THIEVES_TOOLS("Thieves' Tools"),
    HERBALISM_KIT("Herbalism Kit"),
    DISGUISE_KIT("Disguise Kit"),
    FORGERY_KIT("Forgery Kit"),
    POISONERS_KIT("Poisoner's Kit"),
    VEHICLES_LAND("Vehicles (Land)"),
    VEHICLES_WATER("Vehicles (Water)"),
    DRAGONCHESS_SET("Dragonchess Set"),
    THREE_DRAGON_ANTE_SET("Three-Dragon Ante Set");

    private final String displayName;

    ToolProficiency(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static Optional<ToolProficiency> fromDisplayName(String name) {
        return Arrays.stream(values())
                .filter(v -> v.displayName.equalsIgnoreCase(name))
                .findFirst();
    }
}
