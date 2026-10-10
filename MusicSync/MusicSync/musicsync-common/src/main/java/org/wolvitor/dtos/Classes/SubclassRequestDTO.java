package org.wolvitor.dtos.Classes;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.CasterProgression;

// Body for POST/PUT .../subclasses. PUT (renameSubclass) reads name and
// casterProgression, but casterProgression is null-means-unchanged there
// (see SubclassService.renameSubclass) -- classId is ignored there since a
// subclass never moves to another class.
@Getter
@Setter
@NoArgsConstructor
public class SubclassRequestDTO {
    private Long classId;
    private String name;

    // Seeding spec D5: a subclass that grants its own spellcasting overrides
    // its class (model-extensions Task 8). On create, null means no override
    // (the class's own progression then applies via
    // CasterProgressionResolver). On the rename PUT, null instead means
    // "leave it as stored" -- same null-means-unchanged convention as
    // CharacterClass.casterProgression on ClassManagementService.editClass;
    // there's no way to clear it back to null through either route.
    // Hand-written 2-arg constructor rather than @AllArgsConstructor, same
    // pattern as OptionRequestDTO (model-extensions Task 4): this field is
    // set via its setter so the existing 2-arg callers don't break.
    private CasterProgression casterProgression;

    // Derived sheet values: the ability this subclass casts with. null on
    // the rename PUT = unchanged; cleared together with casterProgression.
    private Ability spellcastingAbility;

    // P1: the class whose spell list a casting subclass uses (a global class
    // or one of the campaign's). Only valid with a casting casterProgression.
    // null on the rename PUT = unchanged.
    private Long spellListClassId;

    // PUT only: true clears spellListClass and keeps the progression and
    // ability. false when absent. Sent together with a non-null
    // spellListClassId it is a 400. Ignored on create.
    private boolean clearSpellListClass;

    public SubclassRequestDTO(Long classId, String name) {
        this.classId = classId;
        this.name = name;
    }
}
