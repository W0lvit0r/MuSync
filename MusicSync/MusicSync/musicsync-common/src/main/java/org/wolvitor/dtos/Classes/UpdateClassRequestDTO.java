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
// casterProgression is nullable, and PUT is a full-replace: a request that
// omits it (or sends it as JSON null) clears a previously-set value, same
// as `name` would if the DTO allowed a null name. There is no partial
// ("leave unchanged") mode here -- see ClassManagementService.updateClass.
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class UpdateClassRequestDTO {
    private String name;
    private CasterProgression casterProgression;
}
