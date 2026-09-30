package org.wolvitor.CharacterSheet.derived;

import org.wolvitor.Classes.entities.Feature;

// A feature the character actually has, with where it came from and the
// level that gated it (the class entry's level for class/subclass features,
// the total level for species and feat features).
public record ActiveFeature(Feature feature, String sourceName, int levelBasis, boolean fromFirstClass) {
}
