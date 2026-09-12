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
    private Long classDefinitionId;
    private String className;
    private Die hitDie;
    private Integer level;
    private List<SpellClassDTO> spellcasting;
}
