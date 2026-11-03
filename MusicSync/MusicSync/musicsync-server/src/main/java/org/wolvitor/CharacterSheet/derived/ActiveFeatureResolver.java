package org.wolvitor.CharacterSheet.derived;

import org.wolvitor.CharacterSheet.entities.CharacterBackgroundReplacement;
import org.wolvitor.CharacterSheet.entities.CharacterFeat;
import org.wolvitor.CharacterSheet.entities.CharacterFeatPick;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.Classes.entities.Background;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.Classes.services.FeatFeatures;
import org.wolvitor.Classes.services.FeatPrerequisites;
import org.wolvitor.Classes.services.FeatureTreeOperations;
import org.wolvitor.Classes.services.SpeciesFeatures;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AbilityPurpose;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.SelectionType;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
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

    // Part C2: the linked background's granted parts and picked options. Every
    // part is at level 1 (C1 P3), so no total level is needed to reach them.
    public static Stream<Feature> backgroundFeatures(Background background, PickIndex picks) {
        if (background == null) {
            return Stream.empty();
        }
        return activeFeatures(new CharacterChoices.Source(CharacterChoices.Owner.BACKGROUND, background.getName(),
                background.getFeatures() == null ? List.of() : background.getFeatures(), 1, false), picks);
    }

    // Part C2 P4: each replacement row grants its proficiency while the
    // background is linked. Without a background the rows are never loaded.
    public static List<PassiveEffects.Grant> replacementGrants(Background background,
                                                               List<CharacterBackgroundReplacement> rows) {
        if (background == null || rows == null || rows.isEmpty()) {
            return List.of();
        }
        // A grant's source is only ever bookkeeping: a replacement has no feature of its own.
        Feature replacement = new Feature();
        replacement.setName(background.getName());
        ActiveFeature source = new ActiveFeature(replacement, background.getName(), 1, false);
        List<PassiveEffects.Grant> result = new ArrayList<>();
        for (CharacterBackgroundReplacement row : rows) {
            if (row.getReplacementSkill() != null) {
                result.add(new PassiveEffects.Grant(source, ProficiencyCategory.SKILL, null,
                        row.getReplacementSkill(), ProficencyLevel.FULL));
            } else if (row.getReplacementTool() != null) {
                result.add(new PassiveEffects.Grant(source, ProficiencyCategory.TOOL, row.getReplacementTool(),
                        null, null));
            }
        }
        return result;
    }

    public static List<ActiveFeature> resolve(List<Class> entries, Species species, Background background,
                                              List<CharacterFeat> feats, PickIndex picks) {
        int total = totalLevel(entries);
        List<ActiveFeature> result = new ArrayList<>();
        for (Class entry : entries) {
            grantedClassFeatures(entry, picks).forEach(feature -> result.add(new ActiveFeature(
                    feature, entry.getLinkedClass().getName(), entry.getLevel(), entry.isFirstClass())));
        }
        speciesFeatures(species, total, picks)
                .forEach(feature -> result.add(new ActiveFeature(feature, species.getName(), total, false)));
        backgroundFeatures(background, picks)
                .forEach(feature -> result.add(new ActiveFeature(feature, background.getName(), total, false)));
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
    public static List<PassiveEffects.Grant> pickGrants(List<Class> entries, Species species, Background background,
                                                        int totalLevel, PickIndex picks) {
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
        if (background != null) {
            addPickGrants(CharacterChoices.open(CharacterChoices.sources(List.of(), null, background, totalLevel), picks),
                    picks, background.getName(), result);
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

    // B2a D2: +1 per ability pick of an open score-increase choice, and +1 per
    // "+1" pick of the character's linked feats. Picks of closed choices and
    // surplus picks are ignored (B1 P10); an ability counts at most twice per
    // choice with allowRepeat, once without (D7).
    public static List<PassiveEffects.Increase> scoreIncreases(List<Class> entries, Species species, int totalLevel,
                                                              PickIndex picks, List<CharacterFeat> feats) {
        List<PassiveEffects.Increase> result = new ArrayList<>();
        if (picks.hasAbilities()) {
            for (Class entry : entries) {
                List<CharacterChoices.Source> sources = CharacterChoices.entrySources(entry);
                if (!sources.isEmpty()) {
                    addPickIncreases(CharacterChoices.open(sources, picks), picks,
                            entry.getLinkedClass().getName(), result);
                }
            }
            if (species != null) {
                addPickIncreases(CharacterChoices.open(CharacterChoices.sources(List.of(), species, totalLevel), picks),
                        picks, species.getName(), result);
            }
        }
        result.addAll(featScoreIncreases(feats));
        return result;
    }

    private static void addPickIncreases(List<CharacterChoices.OpenChoice> open, PickIndex picks, String sourceName,
                                         List<PassiveEffects.Increase> result) {
        for (CharacterChoices.OpenChoice choice : open) {
            Feature selection = choice.selection();
            // B3a: a picked spellcasting ability is an open ABILITY choice too.
            if (FeatureTreeOperations.currentType(selection) != SelectionType.ABILITY
                    || selection.getAbilityPurpose() != AbilityPurpose.SCORE_INCREASE) {
                continue;
            }
            ActiveFeature source = new ActiveFeature(selection, sourceName, choice.source().levelBasis(),
                    choice.source().firstClass());
            int most = selection.isAllowRepeat() ? 2 : 1;
            Map<Ability, Integer> seen = new EnumMap<>(Ability.class);
            picks.abilities(selection.getId()).stream().limit(choice.allowed()).forEach(name -> {
                Ability ability = parse(name);
                if (ability != null && seen.merge(ability, 1, Integer::sum) <= most) {
                    result.add(new PassiveEffects.Increase(source, ability, 1, topFeatureName(selection)));
                }
            });
        }
    }

    // The "+1" picks of the linked feats' active score-increase Selections, up
    // to each Selection's pick count. A feat without such a pick loads nothing
    // beyond what its granted features already did.
    public static List<PassiveEffects.Increase> featScoreIncreases(List<CharacterFeat> feats) {
        List<PassiveEffects.Increase> result = new ArrayList<>();
        for (CharacterFeat row : feats) {
            if (row.getFeat() == null || row.getPicks().stream().noneMatch(pick -> pick.getAbility() != null)) {
                continue;
            }
            for (Feature selection : FeatFeatures.activeSelections(row)) {
                if (FeatureTreeOperations.currentType(selection) != SelectionType.ABILITY
                        || selection.getAbilityPurpose() != AbilityPurpose.SCORE_INCREASE) {
                    continue;
                }
                ActiveFeature source = new ActiveFeature(selection, row.getFeat().getName(), 0, false);
                row.getPicks().stream()
                        .filter(pick -> pick.getAbility() != null
                                && sameFeature(pick.getSelectionFeature(), selection))
                        .limit(FeatFeatures.picksNeeded(selection))
                        .forEach(pick -> result.add(new PassiveEffects.Increase(source, pick.getAbility(), 1,
                                row.getFeat().getName())));
            }
        }
        return result;
    }

    // B2b F7/F9: a feat's proficiency picks are grants, up to each Selection's
    // pick count. With a second category a skill pick is a SKILL grant and a
    // value pick belongs to whichever of the two categories it is a constant
    // of. A feat without such a pick loads nothing.
    public static List<PassiveEffects.Grant> featPickGrants(List<CharacterFeat> activeFeats) {
        List<PassiveEffects.Grant> result = new ArrayList<>();
        for (CharacterFeat row : activeFeats) {
            if (row.getFeat() == null || row.getPicks().stream().noneMatch(ActiveFeatureResolver::proficiencyPick)) {
                continue;
            }
            for (Feature selection : FeatFeatures.activeSelections(row)) {
                if (FeatureTreeOperations.currentType(selection) != SelectionType.PROFICIENCY) {
                    continue;
                }
                ActiveFeature source = new ActiveFeature(selection, row.getFeat().getName(), 0, false);
                // As addPickGrants: the choice's grant level, FULL when unset.
                ProficencyLevel level = selection.getProficiencyLevel() == null
                        ? ProficencyLevel.FULL : selection.getProficiencyLevel();
                row.getPicks().stream()
                        .filter(pick -> proficiencyPick(pick) && sameFeature(pick.getSelectionFeature(), selection))
                        .limit(FeatFeatures.picksNeeded(selection))
                        .forEach(pick -> {
                            if (pick.getSkillDefinition() != null) {
                                result.add(new PassiveEffects.Grant(source, ProficiencyCategory.SKILL, null,
                                        pick.getSkillDefinition(), level));
                            } else {
                                ProficiencyCategory category = valueCategory(selection, pick.getProficiencyValue());
                                if (category != null) {
                                    result.add(new PassiveEffects.Grant(source, category, pick.getProficiencyValue(),
                                            null, null));
                                }
                            }
                        });
            }
        }
        return result;
    }

    private static boolean proficiencyPick(CharacterFeatPick pick) {
        return pick.getSkillDefinition() != null || pick.getProficiencyValue() != null;
    }

    // The one of the Selection's two categories `value` is a constant of.
    public static ProficiencyCategory valueCategory(Feature selection, String value) {
        for (ProficiencyCategory category : new ProficiencyCategory[] {
                selection.getProficiencyCategory(), selection.getSecondProficiencyCategory()}) {
            if (category != null && FeatPrerequisites.isProficiency(category, value)) {
                return category;
            }
        }
        return null;   // unknown value: never throws, grants nothing
    }

    // B2b F8: the abilities picked in the active feats' score-increase
    // Selections that also grant the saving throw (Resilient), up to each
    // Selection's pick count.
    public static Set<Ability> featSaveProficiencies(List<CharacterFeat> activeFeats) {
        Set<Ability> result = EnumSet.noneOf(Ability.class);
        for (CharacterFeat row : activeFeats) {
            if (row.getFeat() == null || row.getPicks().stream().noneMatch(pick -> pick.getAbility() != null)) {
                continue;
            }
            for (Feature selection : FeatFeatures.activeSelections(row)) {
                if (FeatureTreeOperations.currentType(selection) != SelectionType.ABILITY
                        || selection.getAbilityPurpose() != AbilityPurpose.SCORE_INCREASE
                        || !selection.isGrantsSavingThrow()) {
                    continue;
                }
                row.getPicks().stream()
                        .filter(pick -> pick.getAbility() != null
                                && sameFeature(pick.getSelectionFeature(), selection))
                        .limit(FeatFeatures.picksNeeded(selection))
                        .forEach(pick -> result.add(pick.getAbility()));
            }
        }
        return result;
    }

    // Ids when both are persisted, identity otherwise (in-memory fixtures).
    public static boolean sameFeature(Feature a, Feature b) {
        if (a.getId() != null && b.getId() != null) {
            return a.getId().equals(b.getId());
        }
        return a == b;
    }

    // The name of the top-level feature a (possibly nested) choice belongs to:
    // "Ability Score Improvement" for an ASI's nested "Abilities" choice.
    public static String topFeatureName(Feature feature) {
        Feature top = feature;
        while (top.getParentFeature() != null) {
            top = top.getParentFeature();
        }
        return top.getName();
    }

    private static Ability parse(String name) {
        try {
            return Ability.valueOf(name);
        } catch (IllegalArgumentException | NullPointerException e) {
            return null;   // the read path never throws on a bad stored value
        }
    }
}
