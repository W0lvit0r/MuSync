package org.wolvitor.CharacterSheet.derived;

import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.entities.SpellClass;
import org.wolvitor.enums.Ability;

// Which ability a class entry casts with. The single rule, shared by the DC /
// attack calculator, the prepared-spell budget and the spellbook view.
public final class SpellcastingAbilities {

    private SpellcastingAbilities() {
    }

    // The imported SpellClass row wins (it's what the PDF said), then the
    // linked subclass's ability, then the linked class's. Null = not a caster.
    public static Ability of(Class entry) {
        if (entry == null) {
            return null;
        }
        if (!entry.getSpellcasting().isEmpty()) {
            SpellClass row = entry.getSpellcasting().get(0);
            if (row.getSpellcastingAbility() != null) {
                return row.getSpellcastingAbility();
            }
        }
        if (entry.getLinkedSubclass() != null && entry.getLinkedSubclass().getSpellcastingAbility() != null) {
            return entry.getLinkedSubclass().getSpellcastingAbility();
        }
        return entry.getLinkedClass() == null ? null : entry.getLinkedClass().getSpellcastingAbility();
    }
}
