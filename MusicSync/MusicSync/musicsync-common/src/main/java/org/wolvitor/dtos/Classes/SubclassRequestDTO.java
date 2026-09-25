package org.wolvitor.dtos.Classes;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.CasterProgression;

// Body for POST/PUT .../subclasses. PUT (renameSubclass) reads name and
// casterProgression -- classId is ignored there since a subclass never moves
// to another class.
@Getter
@Setter
@NoArgsConstructor
public class SubclassRequestDTO {
    private Long classId;
    private String name;

    // Seeding spec D5: a subclass that grants its own spellcasting overrides
    // its class (model-extensions Task 8). Null clears the override -- the
    // class's own progression then applies via CasterProgressionResolver.
    // Hand-written 2-arg constructor rather than @AllArgsConstructor, same
    // pattern as OptionRequestDTO (model-extensions Task 4): this field is
    // set via its setter so the existing 2-arg callers don't break.
    private CasterProgression casterProgression;

    public SubclassRequestDTO(Long classId, String name) {
        this.classId = classId;
        this.name = name;
    }
}
