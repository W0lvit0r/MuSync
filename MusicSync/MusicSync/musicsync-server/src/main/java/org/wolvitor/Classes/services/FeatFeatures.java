package org.wolvitor.Classes.services;

import org.wolvitor.CharacterSheet.entities.CharacterFeat;
import org.wolvitor.CharacterSheet.entities.CharacterFeatPick;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.enums.AbilityPurpose;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.SelectionType;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

// What a character's feat amounts to, shared by the import (D14, D15), the
// sheet (D18) and the payload. Picks are matched by id against the feat tree
// that is already loaded, so the LAZY pick references are never initialised.
public final class FeatFeatures {

    private FeatFeatures() {
    }

    // D8: the one pick-count row's picks; 0 for anything that isn't a Selection.
    public static int picksNeeded(Feature selection) {
        return selection.getPickCounts() == null || selection.getPickCounts().isEmpty()
                ? 0 : selection.getPickCounts().get(0).getPicks();
    }

    // D14: picked by the import, never matched against pick lines.
    public static boolean isSpellcastingSelection(Feature feature) {
        return feature.getKind() == FeatureKind.CHOICE
                && feature.getSelectionType() == SelectionType.ABILITY
                && feature.getAbilityPurpose() == AbilityPurpose.SPELLCASTING;
    }

    public static Set<Long> pickedOptionIds(CharacterFeat row) {
        Set<Long> ids = new HashSet<>();
        for (CharacterFeatPick pick : row.getPicks()) {
            if (pick.getOptionFeature() != null) {
                ids.add(pick.getOptionFeature().getId());
            }
        }
        return ids;
    }

    // D11: the feat's own Selections and those under a picked option, depth
    // first -- each Selection, then the Selections under its picked options.
    public static List<Feature> activeSelections(CharacterFeat row) {
        List<Feature> result = new ArrayList<>();
        if (row.getFeat() == null) {
            return result;
        }
        Set<Long> picked = pickedOptionIds(row);
        for (Feature part : row.getFeat().getFeatures()) {
            if (part.getKind() == FeatureKind.CHOICE) {
                collectActive(part, picked, result);
            }
        }
        return result;
    }

    private static void collectActive(Feature selection, Set<Long> picked, List<Feature> result) {
        result.add(selection);
        for (Feature option : selection.getOptions()) {
            if (option.getKind() == FeatureKind.OPTION && picked.contains(option.getId())) {
                for (Feature nested : option.getOptions()) {
                    if (nested.getKind() == FeatureKind.CHOICE) {
                        collectActive(nested, picked, result);
                    }
                }
            }
        }
    }

    // D18, A4: the feat's GRANTED parts plus every picked option of an active
    // Selection, in tree order. No level gate (D5).
    public static Stream<Feature> grantedFeatures(CharacterFeat row) {
        if (row.getFeat() == null) {
            return Stream.empty();
        }
        Set<Long> picked = pickedOptionIds(row);
        List<Feature> result = new ArrayList<>();
        for (Feature part : row.getFeat().getFeatures()) {
            if (part.getKind() == FeatureKind.GRANTED) {
                result.add(part);
            } else if (part.getKind() == FeatureKind.CHOICE) {
                collectPickedOptions(part, picked, result);
            }
        }
        return result.stream();
    }

    private static void collectPickedOptions(Feature selection, Set<Long> picked, List<Feature> result) {
        for (Feature option : selection.getOptions()) {
            if (option.getKind() != FeatureKind.OPTION || !picked.contains(option.getId())) {
                continue;
            }
            result.add(option);
            for (Feature nested : option.getOptions()) {
                if (nested.getKind() == FeatureKind.CHOICE) {
                    collectPickedOptions(nested, picked, result);
                }
            }
        }
    }
}
