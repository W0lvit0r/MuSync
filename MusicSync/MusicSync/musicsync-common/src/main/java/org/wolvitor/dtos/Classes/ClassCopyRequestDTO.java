package org.wolvitor.dtos.Classes;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Body for POST /{campaignId}/classes/{classId}/copy (class-model-merge
// Task 6). The body itself is optional; a null or blank name means "use
// '<Global> (Homebrew)'", numbered if that is already taken.
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ClassCopyRequestDTO {
    private String name;
}
