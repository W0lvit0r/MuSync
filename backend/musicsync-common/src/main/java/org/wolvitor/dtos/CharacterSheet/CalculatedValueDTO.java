package org.wolvitor.dtos.CharacterSheet;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

// The resolved value for one of MUSYNC-134's seven adjustable-value types,
// plus the Modifications that produced it. Null at the CharacterDTO/
// CharacterSkillDTO field level (not this class's own fields) means the
// underlying raw Base-Value was never imported -- see CharacterDtoAssembler.
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CalculatedValueDTO {
    private int value;
    private List<ModificationDTO> modifications;
}
