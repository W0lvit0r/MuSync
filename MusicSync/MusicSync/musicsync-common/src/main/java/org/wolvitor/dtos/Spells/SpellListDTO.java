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
    private List<IdNameDTO> globalClasses;
    private List<IdNameDTO> homebrewClasses;
    private List<IdNameDTO> spells;
}
