package org.wolvitor.dtos.CharacterSheet;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// A standard skill the editor can offer in a skill choice.
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CatalogSkillDTO {
    private Long id;
    private String name;
}
