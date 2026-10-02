package org.wolvitor.CharacterSheet.derived;

import org.wolvitor.CharacterSheet.entities.CharacterFeat;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.Classes.services.FeatFeatures;
import org.wolvitor.Classes.services.FeatureTreeOperations;
import org.wolvitor.Classes.services.SpeciesFeatures;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.SelectionType;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

// Which features a character actually has -- the one gating rule shared by
// the sheet's passives (derived-sheet-values D3), the actions payload and
// the conditions projection, so the three can't drift apart.
public final class ActiveFeatureResolver {

    private ActiveFeatureResolver() {
    }

    // B8: the source's GRANTED features up to its level, plus the picked options
    // of its open choices (recursively through picked options), in tree order.
    // A choice without option picks is never walked, so a character without
    // picks costs no extra query here.
    public static Stream<Feature> activeFeatures(CharacterChoices.Source source, PickIndex picks) {
        List<Feature> result = new ArrayList<>();
        for (Feature feature : source.features()) {
            if (feature.getLevel() > source.levelBasis()) {
                continue;
            }
            if (feature.getKind() == FeatureKind.GRANTED) {
                result.add(feature);
            } else if (feature.getKind() == FeatureKind.CHOICE && picks.hasOptions(feature.getId())
                    && CharacterChoices.scopeMatches(feature, source)) {
                collectPicked(feature, source, picks, result);
            }
        }
        return result.stream();
    }

    private static void collectPicked(Feature selection, CharacterChoices.Source source, PickIndex picks,
                                      List<Feature> result) {
        if (!CharacterChoices.pickable(selection)) {
            return;
        }
        CharacterChoices.OpenChoice choice = new CharacterChoices.OpenChoice(
                selection, source, CharacterChoices.picksAt(selection, source.levelBasis()));
        for (Feature option : CharacterChoices.pickedOptions(choice, picks)) {
            result.add(option);
            for (Feature nested : option.getOptions()) {
                if (nested.getKind() == FeatureKind.CHOICE && picks.hasOptions(nested.getId())) {
                    collectPicked(nested, source, picks, result);
                }
            }
        }
    }

    // D17 + B8: the linked class's and subclass's active features. SUBCLASS_SELECTION
    // and unpicked CHOICE/OPTION features never reach the sheet. A null level
    // (the importer could not parse it) or an unlinked entry yields nothing:
    // guessing would silently grant abilities.
    public static Stream<Feature> grantedClassFeatures(Class entry, PickIndex picks) {
        return CharacterChoices.entrySources(entry).stream().flatMap(source -> activeFeatures(source, picks));
    }

    // Species D13 + B8: the linked species' active features up to the total level.
    public static Stream<Feature> speciesFeatures(Species species, int totalLevel, PickIndex picks) {
        if (species == null) {
            return Stream.empty();
        }
        return activeFeatures(new CharacterChoices.Source(CharacterChoices.Owner.SPECIES, species.getName(),
                species.getFeatures() == null ? List.of() : species.getFeatures(), totalLevel, false), picks);
    }

    public static int totalLevel(List<Class> entries) {
        return SpeciesFeatures.totalLevel(entries.stream()
                .map(Class::getLevel)
                .filter(Objects::nonNull)
                .filter(level -> level > 0)
                .mapToLong(Integer::longValue)
                .sum());
    }

    public static List<ActiveFeature> resolve(List<Class> entries, Species species, List<CharacterFeat> feats,
                                              PickIndex picks) {
        int total = totalLevel(entries);
        List<ActiveFeature> result = new ArrayList<>();
        for (Class entry : entries) {
            grantedClassFeatures(entry, picks).forEach(feature -> result.add(new ActiveFeature(
                    feature, entry.getLinkedClass().getName(), entry.getLevel(), entry.isFirstClass())));
        }
        speciesFeatures(species, total, picks)
                .forEach(feature -> result.add(new ActiveFeature(feature, species.getName(), total, false)));
        for (CharacterFeat row : feats) {
            if (row.getFeat() != null) {
                FeatFeatures.grantedFeatures(row)
                        .forEach(feature -> result.add(new ActiveFeature(feature, row.getFeat().getName(), total, false)));
            }
        }
        return result;
    }

    // B9: every proficiency pick of an open choice is a grant. Source name and
    // level basis follow the choice's owner, as for granted features.
    public static List<PassiveEffects.Grant> pickGrants(List<Class> entries, Species species, int totalLevel,
                                                        PickIndex picks) {
        if (!picks.hasProficiencies()) {
            return List.of();
        }
        List<PassiveEffects.Grant> result = new ArrayList<>();
        for (Class entry : entries) {
            List<CharacterChoices.Source> sources = CharacterChoices.entrySources(entry);
            if (!sources.isEmpty()) {
                addPickGrants(CharacterChoices.open(sources, picks), picks, entry.getLinkedClass().getName(), result);
            }
        }
        if (species != null) {
            addPickGrants(CharacterChoices.open(CharacterChoices.sources(List.of(), species, totalLevel), picks),
                    picks, species.getName(), result);
        }
        return result;
    }

    private static void addPickGrants(List<CharacterChoices.OpenChoice> open, PickIndex picks, String sourceName,
                                      List<PassiveEffects.Grant> result) {
        for (CharacterChoices.OpenChoice choice : open) {
            Feature selection = choice.selection();
            if (FeatureTreeOperations.currentType(selection) != SelectionType.PROFICIENCY) {
                continue;
            }
            ActiveFeature source = new ActiveFeature(selection, sourceName, choice.source().levelBasis(),
                    choice.source().firstClass());
            if (selection.getProficiencyCategory() == ProficiencyCategory.SKILL) {
                ProficencyLevel level = selection.getProficiencyLevel() == null
                        ? ProficencyLevel.FULL : selection.getProficiencyLevel();
                picks.skillIds(selection.getId()).stream().distinct().limit(choice.allowed())
                        .map(picks::skill).filter(Objects::nonNull)
                        .forEach(skill -> result.add(
                                new PassiveEffects.Grant(source, ProficiencyCategory.SKILL, null, skill, level)));
            } else {
                picks.values(selection.getId()).stream().distinct().limit(choice.allowed())
                        .forEach(value -> result.add(new PassiveEffects.Grant(
                                source, selection.getProficiencyCategory(), value, null, null)));
            }
        }
    }
}
