package org.wolvitor.dtos.Classes;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Body for PUT /{campaignId}/class-entries/{entryId}/subclass (subclasses
// spec D12, amendment A1): the subclass the DM links this character's class
// entry to. A null subclassId clears the link. A separate route rather than a
// field on ClassEntryAssignmentRequestDTO, so a caller sending only
// {classId} can never clear the subclass by leaving the key out.
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ClassEntrySubclassRequestDTO {
    private Long subclassId;
}
