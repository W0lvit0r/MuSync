package org.wolvitor.CharacterSheet.services;

import org.springframework.stereotype.Service;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.enums.CasterProgression;

@Service
public class CasterProgressionResolver {

    // A class entry uses exactly one class (global or homebrew) since the
    // class-model merge. No link, or a progression never set, is a
    // non-caster -- never a guess.
    public CasterProgression resolve(Class classEntry) {
        CharacterClass linked = classEntry.getLinkedClass();
        if (linked != null && linked.getCasterProgression() != null) {
            return linked.getCasterProgression();
        }
        return CasterProgression.NONE;
    }
}
