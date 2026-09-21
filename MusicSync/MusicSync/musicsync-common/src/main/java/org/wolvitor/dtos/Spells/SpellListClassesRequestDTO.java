package org.wolvitor.dtos.Spells;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

// Body of PUT /api/{campaignId}/spelllists/{listId}/classes: the full set
// of class ids (global or this campaign's homebrew), replacing the old set.
// globalClassIds/homebrewClassIds are the pre-merge shape. They are kept
// only so an old app version gets a 400 telling it to update, instead of
// its request being read as "no classes" and wiping the list (D10).
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class SpellListClassesRequestDTO {
    private List<Long> classIds;
    private List<Long> globalClassIds;
    private List<Long> homebrewClassIds;
}
