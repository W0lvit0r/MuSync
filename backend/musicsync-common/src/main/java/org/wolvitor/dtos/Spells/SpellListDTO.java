package org.wolvitor.dtos.Spells;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class SpellListDTO {
    private Long id;
    private Long campaignId;
    private String name;
    // Global classes and this campaign's homebrew classes in one list since
    // the class-model merge (D10).
    private List<IdNameDTO> classes;
    private List<IdNameDTO> spells;
}
