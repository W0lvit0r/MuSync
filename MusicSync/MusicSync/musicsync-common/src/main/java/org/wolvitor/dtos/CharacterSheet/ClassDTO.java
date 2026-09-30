package org.wolvitor.dtos.CharacterSheet;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.Die;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
public class ClassDTO {
    private Long id;
    // The linked class (global or homebrew); null when the import found no match.
    private Long classId;
    private String className;
    private Die hitDie;
    private Integer level;
    // The entry SheetCalculator treats as the character's first class (saves, full first-level die).
    private boolean firstClass;
    private List<SpellClassDTO> spellcasting;
}
