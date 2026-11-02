package org.wolvitor.CharacterSheet.derived;

import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterFeat;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.Classes.entities.Background;

import java.util.ArrayList;
import java.util.List;

// Everything the calculator reads, gathered once by navigating the entity
// graph -- no repositories.
public record SheetContext(Character character, List<Class> entries, Class firstClass, int totalLevel,
                           List<ActiveFeature> activeFeatures, PassiveEffects passives) {

    public static SheetContext of(Character character) {
        return of(character, null);
    }

    // B2b F6: the context as if the `excluded` feat row (by identity) were not
    // active -- none of its features, picks or grants count.
    public static SheetContext of(Character character, CharacterFeat excluded) {
        List<Class> entries = character.getClasses() == null ? List.of() : character.getClasses();
        Class first = entries.stream().filter(Class::isFirstClass).findFirst().orElse(null);
        PickIndex picks = PickIndex.of(character.getPicks() == null ? List.of() : character.getPicks());
        int total = ActiveFeatureResolver.totalLevel(entries);
        // B2b F4: only the active feat rows count, worked out once.
        List<CharacterFeat> feats = CharacterChoices.activeFeats(
                character.getFeats() == null ? List.of() : character.getFeats(),
                entries, character.getLinkedSpecies(), total, picks);
        if (excluded != null) {
            feats = feats.stream().filter(row -> row != excluded).toList();
        }
        Background background = character.getLinkedBackground();
        List<ActiveFeature> active = ActiveFeatureResolver.resolve(entries, character.getLinkedSpecies(), background,
                feats, picks);
        List<PassiveEffects.Grant> pickGrants = new ArrayList<>(ActiveFeatureResolver.pickGrants(entries,
                character.getLinkedSpecies(), background, total, picks));
        pickGrants.addAll(ActiveFeatureResolver.featPickGrants(feats));
        if (background != null) {
            pickGrants.addAll(ActiveFeatureResolver.replacementGrants(background, character.getBackgroundReplacements()));
        }
        List<PassiveEffects.Increase> increases = ActiveFeatureResolver.scoreIncreases(entries,
                character.getLinkedSpecies(), total, picks, feats);
        return new SheetContext(character, entries, first, total, active,
                PassiveEffects.of(active, pickGrants, increases, ActiveFeatureResolver.featSaveProficiencies(feats)));
    }
}
