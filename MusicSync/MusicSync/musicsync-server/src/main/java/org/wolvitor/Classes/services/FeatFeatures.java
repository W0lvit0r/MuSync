package org.wolvitor.Classes.services;

import org.wolvitor.CharacterSheet.derived.PickIndex;
import org.wolvitor.CharacterSheet.entities.CharacterFeat;
import org.wolvitor.CharacterSheet.entities.CharacterFeatPick;
import org.wolvitor.Classes.entities.Feat;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.enums.AbilityPurpose;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.SelectionType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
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

    // B3a P6: a spellcasting ability with several allowed abilities is the
    // player's pick; with exactly one it is filled by the server (F10).
    public static boolean isPickedSpellcastingSelection(Feature feature) {
        return isSpellcastingSelection(feature) && feature.getSelectionAbilities().size() > 1;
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

    // B2b P7 / B3a P6: what a draft picks on a feat -- options, "+1"
    // abilities, proficiencies, spells and a spellcasting ability with several
    // allowed abilities; never the one-ability spellcasting pick.
    public static boolean draftPickable(Feature selection) {
        SelectionType type = FeatureTreeOperations.currentType(selection);
        if (type == SelectionType.ABILITY) {
            return selection.getAbilityPurpose() == AbilityPurpose.SCORE_INCREASE
                    || isPickedSpellcastingSelection(selection);
        }
        return type == SelectionType.OPTIONS || type == SelectionType.PROFICIENCY || type == SelectionType.SPELLS;
    }

    // The draft-side twin of activeSelections: the feat's own Selections, each
    // followed by those under its picked options (the first picksNeeded
    // distinct ones, in pick order), depth first.
    public static List<Feature> draftSelections(Feat feat, PickIndex picks) {
        List<Feature> result = new ArrayList<>();
        for (Feature part : feat.getFeatures()) {
            if (part.getKind() == FeatureKind.CHOICE) {
                collectDraft(part, picks, result);
            }
        }
        return result;
    }

    private static void collectDraft(Feature selection, PickIndex picks, List<Feature> result) {
        result.add(selection);
        if (!picks.hasOptions(selection.getId())) {
            return;
        }
        Map<Long, Feature> own = new HashMap<>();
        for (Feature option : selection.getOptions()) {
            if (option.getKind() == FeatureKind.OPTION) {
                own.put(option.getId(), option);
            }
        }
        List<Feature> picked = picks.optionIds(selection.getId()).stream().distinct()
                .map(own::get).filter(Objects::nonNull)
                .limit(picksNeeded(selection)).toList();
        for (Feature option : picked) {
            for (Feature nested : option.getOptions()) {
                if (nested.getKind() == FeatureKind.CHOICE) {
                    collectDraft(nested, picks, result);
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
