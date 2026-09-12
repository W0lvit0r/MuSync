package org.wolvitor.dtos.CharacterSheet;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.DefenseTypes;
import org.wolvitor.enums.Defendables;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class DefenseEntryDTO {
    private DefenseTypes defenseType;
    private Defendables defendable;
}
