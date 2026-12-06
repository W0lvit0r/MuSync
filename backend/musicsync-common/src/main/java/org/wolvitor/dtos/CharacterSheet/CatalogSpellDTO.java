package org.wolvitor.dtos.CharacterSheet;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.SpellSchool;

import java.util.List;

// A spell the editor can offer in a spell choice. classIds are the classes
// whose list holds the spell in this campaign (seeded lists, the DM's lists,
// and the campaign's homebrew classes replacing one of those).
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CatalogSpellDTO {
    private Long id;
    private String name;
    private int level;
    private SpellSchool school;
    private boolean ritual;
    private boolean attackRoll;
    private boolean homebrew;
    private boolean concentration;
    private List<Long> classIds;
}
