package org.wolvitor.dtos.CharacterSheet;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.ModificationOrigin;
import org.wolvitor.enums.ModificationType;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ModificationDTO {
    private ModificationType type;
    private ModificationOrigin origin;
    private Integer value;
    private String label;
}
