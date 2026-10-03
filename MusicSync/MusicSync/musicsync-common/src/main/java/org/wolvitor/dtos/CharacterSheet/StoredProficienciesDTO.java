package org.wolvitor.dtos.CharacterSheet;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

// Character creation B2b P2: the stored armor, weapon and tool proficiencies
// of an (imported) character, as constant names, sorted.
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class StoredProficienciesDTO {
    private List<String> armor = new ArrayList<>();
    private List<String> weapons = new ArrayList<>();
    private List<String> tools = new ArrayList<>();
}
