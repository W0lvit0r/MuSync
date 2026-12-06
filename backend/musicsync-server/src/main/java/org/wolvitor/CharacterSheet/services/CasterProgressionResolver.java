package org.wolvitor.CharacterSheet.services;

import org.springframework.stereotype.Service;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.enums.CasterProgression;

@Service
public class CasterProgressionResolver {

    // A class entry uses exactly one class (global or homebrew) since the
    // class-model merge. No link, or a progression never set, is a
    // non-caster -- never a guess.
    //
    // Seeding spec D5: a subclass that grants casting (EK/AT) overrides its
    // class. A subclass with no progression of its own defers to the class.
    public CasterProgression resolve(Class classEntry) {
        Subclass linkedSubclass = classEntry.getLinkedSubclass();
        if (linkedSubclass != null && linkedSubclass.getCasterProgression() != null) {
            return linkedSubclass.getCasterProgression();
        }
        CharacterClass linked = classEntry.getLinkedClass();
        if (linked != null && linked.getCasterProgression() != null) {
            return linked.getCasterProgression();
        }
        return CasterProgression.NONE;
    }
}
