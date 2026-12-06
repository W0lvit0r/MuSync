package org.wolvitor.dtos.Classes;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Body for PUT /{campaignId}/class-entries/{entryId} (class-model-merge
// Task 5): the class -- global or this campaign's own -- the DM is
// assigning this character's class entry to.
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ClassEntryAssignmentRequestDTO {
    private Long classId;
}
