package org.wolvitor.CharacterSheet.derived;

import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterFeat;
import org.wolvitor.CharacterSheet.entities.Class;

import java.util.List;

// Everything the calculator reads, gathered once by navigating the entity
// graph -- no repositories.
public record SheetContext(Character character, List<Class> entries, Class firstClass, int totalLevel,
                           List<ActiveFeature> activeFeatures, PassiveEffects passives) {

    public static SheetContext of(Character character) {
        List<Class> entries = character.getClasses() == null ? List.of() : character.getClasses();
        Class first = entries.stream().filter(Class::isFirstClass).findFirst().orElse(null);
        List<CharacterFeat> feats = character.getFeats() == null ? List.of() : character.getFeats();
        PickIndex picks = PickIndex.of(character.getPicks() == null ? List.of() : character.getPicks());
        int total = ActiveFeatureResolver.totalLevel(entries);
        List<ActiveFeature> active = ActiveFeatureResolver.resolve(entries, character.getLinkedSpecies(), feats, picks);
        List<PassiveEffects.Grant> pickGrants = ActiveFeatureResolver.pickGrants(entries, character.getLinkedSpecies(),
                total, picks);
        List<PassiveEffects.Increase> increases = ActiveFeatureResolver.scoreIncreases(entries,
                character.getLinkedSpecies(), total, picks, feats);
        return new SheetContext(character, entries, first, total, active,
                PassiveEffects.of(active, pickGrants, increases));
    }
}
