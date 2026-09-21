package org.wolvitor.dtos.Classes;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Body for PUT /{campaignId}/classes/{classId}/replaces (class-model-merge
// Task 5, D8). A null replacesClassId clears the link -- this is a
// full-replace endpoint, unlike UpdateClassRequestDTO's fields, since
// "replaces nothing" is a real, reachable state a DM can choose.
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ClassReplacesRequestDTO {
    private Long replacesClassId;
}
