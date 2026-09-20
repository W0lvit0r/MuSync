package org.wolvitor.dtos.Classes;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.CasterProgression;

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
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class UpdateClassRequestDTO {
    private String name;
    private CasterProgression casterProgression;
}
