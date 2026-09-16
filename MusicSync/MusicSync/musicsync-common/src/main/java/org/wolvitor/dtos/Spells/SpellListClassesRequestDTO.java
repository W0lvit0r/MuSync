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
public class SpellListClassesRequestDTO {
    private List<Long> globalClassIds;
    private List<Long> homebrewClassIds;
}
