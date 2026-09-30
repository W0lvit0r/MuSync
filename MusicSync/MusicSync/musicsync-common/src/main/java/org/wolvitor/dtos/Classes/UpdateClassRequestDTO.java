package org.wolvitor.dtos.Classes;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.CasterProgression;
import org.wolvitor.enums.Die;

import java.util.List;

// Body for PUT /{campaignId}/classes/{classId}. Deliberately its own type
// rather than a widened ClassRequestDTO: ClassRequestDTO is also the body
// for POST /{campaignId}/classes (createClass), and createClass has no
// casterProgression support -- adding the field there would let a caller
// send it on create and have it silently dropped. Keeping the two routes on
// separate DTOs means every field on this type is one the PUT handler
// actually reads.
//
// casterProgression is nullable, and null means "leave unchanged" here --
// NOT "clear it." The frontend's existing rename flow (ClassList.tsx ->
// useClassesData.renameClass -> classesService.renameClass) sends a body
// containing only {name}; if omitting this field cleared it, every rename
// would silently wipe a class's spell-slot progression. There is
// deliberately no way to reset the field to null through this API -- NONE
// is the explicit "does not cast" value once a DM has made a decision; null
// is only "nobody has decided yet," set at creation and never revisited.
// See ClassManagementService.updateClass.
//
// hitDie/mainAbilities follow the same rule: null or absent = unchanged; an
// empty mainAbilities list clears it.
@Getter
@Setter
@NoArgsConstructor
public class UpdateClassRequestDTO {
    private String name;
    private CasterProgression casterProgression;
    private Die hitDie;
    private List<Ability> mainAbilities;

    // null = unchanged; [] clears; at most two, no repeats/nulls.
    private List<Ability> savingThrowProficiencies;
    // null = unchanged.
    private Ability spellcastingAbility;

    // Hand-written rather than @AllArgsConstructor: this 2-arg shape is
    // relied on by many existing callers (ClassManagementServiceTest,
    // ClassControllerTest), and widening it to 4 args would break every one
    // of them. The new fields are set with setters -- same pattern as
    // CharacterClass.java and ClassDTO.java.
    public UpdateClassRequestDTO(String name, CasterProgression casterProgression) {
        this.name = name;
        this.casterProgression = casterProgression;
    }
}
