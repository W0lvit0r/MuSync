package org.wolvitor.dtos.CharacterSheet;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
public class ClassEntryDraftDTO {
    private Long classId;
    private Integer level;
    private Long subclassId;
    // B3b: the spells chosen through this class (cantrips and known or
    // prepared spells, one list). In a draft, null (the key is absent) leaves
    // the entry's stored spells alone (T13), so this field must never get an
    // initialiser; [] removes them. In the editor data it is always a list:
    // the entry's stored chosen spells.
    private List<Long> spellIds;
}
