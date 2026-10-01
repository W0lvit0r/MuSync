package org.wolvitor.dtos.CharacterSheet;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class ClassEntryDraftDTO {
    private Long classId;
    private Integer level;
    private Long subclassId;
}
