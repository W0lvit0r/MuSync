package org.wolvitor.enums;

public enum SpellAccessType {
    PERMANENT, LIMITED,
    // ALWAYS_PREPARED renders prepared and never counts against the prepared budget; EXPANDED_LIST makes the spell choosable (badged), never granted. Both behave like PERMANENT for maxUses/regainAt/useCost (D5).
    ALWAYS_PREPARED, EXPANDED_LIST
}
