package org.wolvitor.CharacterSheet.derived;

import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterFeat;
import org.wolvitor.CharacterSheet.entities.CharacterSkill;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.Classes.entities.Background;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.FeaturePickCount;
import org.wolvitor.Classes.entities.Passive;
import org.wolvitor.Classes.entities.ProficiencyEffect;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.Classes.services.FeatFeatures;
import org.wolvitor.Classes.services.FeatureTreeOperations;
import org.wolvitor.enums.AbilityPurpose;
import org.wolvitor.enums.ClassScope;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.SelectionType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.IntSupplier;
import java.util.stream.Collectors;

// Character creation B4/B12: which choices a character has and how many
// picks each allows. Pure rules over the catalogue trees, shared by the
// draft validator and the sheet derivation; mirrored by the frontend's
// picks.ts.
public final class CharacterChoices {

    private CharacterChoices() {
    }

    public enum Owner { CLASS, SPECIES, BACKGROUND }

    // One list of features choices can come from: a class entry's class, its
    // subclass, the species or the background. levelBasis is the entry's
    // level, or the total level for the species and the background.
    public record Source(Owner owner, String name, List<Feature> features, int levelBasis, boolean firstClass) {
    }

    public record OpenChoice(Feature selection, Source source, int allowed) {
    }

    // B4: the pick-count row for the highest level reached; 0 before the first row.
    public static int picksAt(Feature selection, int levelBasis) {
        int picks = 0;
        if (selection.getPickCounts() != null) {
            for (FeaturePickCount row : selection.getPickCounts()) {
                if (row.getLevel() <= levelBasis) {
                    picks = Math.max(picks, row.getPicks());
                }
            }
        }
        return picks;
    }

    public static boolean scopeMatches(Feature selection, Source source) {
        ClassScope scope = selection.getClassScope();
        if (scope == null || scope == ClassScope.ANY || source.owner() != Owner.CLASS) {
            return true;
        }
        return (scope == ClassScope.FIRST_CLASS) == source.firstClass();
    }

    // B1: OPTIONS and PROFICIENCY. B2a D6: ABILITY choices that increase scores.
    // B2b F2: FEAT choices (their pick is a feat row, not a pick row).
    // B3a: SPELLS choices, and a spellcasting ability with several allowed
    // abilities. An OPTIONS choice whose every option nests a choice nobody
    // picks (a one-ability spellcasting choice) waits.
    public static boolean pickable(Feature selection) {
        SelectionType type = FeatureTreeOperations.currentType(selection);
        if (type == SelectionType.PROFICIENCY) {
            return true;
        }
        if (type == SelectionType.FEAT) {
            return true;
        }
        if (type == SelectionType.SPELLS) {
            return true;
        }
        if (type == SelectionType.ABILITY) {
            return selection.getAbilityPurpose() == AbilityPurpose.SCORE_INCREASE
                    || FeatFeatures.isPickedSpellcastingSelection(selection);
        }
        if (type != SelectionType.OPTIONS) {
            return false;
        }
        List<Feature> options = optionsOf(selection);
        return options.isEmpty() || !options.stream().allMatch(CharacterChoices::nestsALaterChoice);
    }

    private static boolean nestsALaterChoice(Feature option) {
        return option.getOptions() != null && option.getOptions().stream()
                .anyMatch(nested -> nested.getKind() == FeatureKind.CHOICE && !pickable(nested));
    }

    private static List<Feature> optionsOf(Feature selection) {
        return selection.getOptions() == null ? List.of() : selection.getOptions().stream()
                .filter(option -> option.getKind() == FeatureKind.OPTION).toList();
    }

    public static List<Source> entrySources(Class entry) {
        if (entry.getLevel() == null || entry.getLinkedClass() == null) {
            return List.of();
        }
        List<Source> result = new ArrayList<>();
        CharacterClass cls = entry.getLinkedClass();
        result.add(new Source(Owner.CLASS, cls.getName(), features(cls.getFeatures()), entry.getLevel(), entry.isFirstClass()));
        Subclass subclass = entry.getLinkedSubclass();
        if (subclass != null) {
            result.add(new Source(Owner.CLASS, subclass.getName(), features(subclass.getFeatures()),
                    entry.getLevel(), entry.isFirstClass()));
        }
        return result;
    }

    public static List<Source> sources(List<Class> entries, Species species, int totalLevel) {
        return sources(entries, species, null, totalLevel);
    }

    public static List<Source> sources(List<Class> entries, Species species, Background background, int totalLevel) {
        List<Source> result = new ArrayList<>();
        entries.forEach(entry -> result.addAll(entrySources(entry)));
        if (species != null) {
            result.add(new Source(Owner.SPECIES, species.getName(), features(species.getFeatures()), totalLevel, false));
        }
        if (background != null) {
            result.add(new Source(Owner.BACKGROUND, background.getName(), features(background.getFeatures()),
                    totalLevel, false));
        }
        return result;
    }

    private static List<Feature> features(List<Feature> features) {
        return features == null ? List.of() : features;
    }

    // Top-level choices that are reached and in scope, each followed by the
    // nested choices of its picked options (B12), depth first.
    public static List<OpenChoice> open(List<Source> sources, PickIndex picks) {
        List<OpenChoice> result = new ArrayList<>();
        for (Source source : sources) {
            for (Feature feature : source.features()) {
                if (feature.getKind() == FeatureKind.CHOICE && feature.getLevel() <= source.levelBasis()
                        && scopeMatches(feature, source)) {
                    collect(feature, source, picks, result);
                }
            }
        }
        return result;
    }

    private static void collect(Feature selection, Source source, PickIndex picks, List<OpenChoice> result) {
        if (!pickable(selection)) {
            return;
        }
        OpenChoice choice = new OpenChoice(selection, source, picksAt(selection, source.levelBasis()));
        result.add(choice);
        for (Feature option : pickedOptions(choice, picks)) {
            for (Feature nested : option.getOptions()) {
                if (nested.getKind() == FeatureKind.CHOICE) {
                    collect(nested, source, picks, result);
                }
            }
        }
    }

    // P10: the first `allowed` distinct picked options, in pick order. Never
    // touches the options collection when the choice has no option pick.
    public static List<Feature> pickedOptions(OpenChoice choice, PickIndex picks) {
        if (FeatureTreeOperations.currentType(choice.selection()) != SelectionType.OPTIONS
                || !picks.hasOptions(choice.selection().getId())) {
            return List.of();
        }
        Map<Long, Feature> byId = new HashMap<>();
        optionsOf(choice.selection()).forEach(option -> byId.put(option.getId(), option));
        return picks.optionIds(choice.selection().getId()).stream().distinct()
                .map(byId::get).filter(Objects::nonNull)
                .limit(choice.allowed()).toList();
    }

    // B2b F4: the feat rows that count -- every unattached row, and every row
    // whose FEAT choice is open. A character without attached feats costs nothing.
    public static List<CharacterFeat> activeFeats(Character character) {
        List<CharacterFeat> feats = character.getFeats() == null ? List.of() : character.getFeats();
        List<Class> entries = character.getClasses() == null ? List.of() : character.getClasses();
        return activeFeats(feats, entries, character.getLinkedSpecies(), ActiveFeatureResolver.totalLevel(entries),
                feats.stream().anyMatch(CharacterChoices::attached) && character.getPicks() != null
                        ? PickIndex.of(character.getPicks()) : PickIndex.EMPTY);
    }

    // A background's choices are never FEAT choices (BackgroundService), so
    // it plays no part in which feat rows are active.
    public static List<CharacterFeat> activeFeats(List<CharacterFeat> feats, List<Class> entries, Species species,
                                                  int totalLevel, PickIndex picks) {
        return activeFeats(feats, entries, species, () -> totalLevel, picks);
    }

    // For callers whose total level is a query: it is asked for only when a
    // row is attached and a species (the one source it gates) is linked.
    public static List<CharacterFeat> activeFeats(List<CharacterFeat> feats, List<Class> entries, Species species,
                                                  IntSupplier totalLevel, PickIndex picks) {
        if (feats.stream().noneMatch(CharacterChoices::attached)) {
            return feats;
        }
        int speciesLevel = species == null ? 1 : totalLevel.getAsInt();
        Set<Long> openFeatChoices = open(sources(entries, species, speciesLevel), picks).stream()
                .map(OpenChoice::selection)
                .filter(selection -> FeatureTreeOperations.currentType(selection) == SelectionType.FEAT)
                .map(Feature::getId).collect(Collectors.toSet());
        return feats.stream()
                .filter(row -> !attached(row) || openFeatChoices.contains(row.getChoiceFeature().getId()))
                .toList();
    }

    // B2b F1: the row fills a FEAT choice. The reference is a lazy proxy: only
    // its id is ever read.
    public static boolean attached(CharacterFeat row) {
        return row.getChoiceFeature() != null;
    }

    // P3: skills the stored character is proficient in whatever the draft says:
    // its stored level, or a SKILL grant or skill pick of one of its active
    // feats (B2b F4).
    public static Set<Long> proficientBaseline(Character character) {
        Set<Long> ids = new HashSet<>();
        if (character.getSkills() != null) {
            for (CharacterSkill skill : character.getSkills()) {
                ProficencyLevel level = skill.getProficiency();
                if ((level == ProficencyLevel.FULL || level == ProficencyLevel.EXPERTISE) && skill.getSkillDefinition() != null) {
                    ids.add(skill.getSkillDefinition().getId());
                }
            }
        }
        List<CharacterFeat> feats = activeFeats(character);
        for (CharacterFeat row : feats) {
            FeatFeatures.grantedFeatures(row).forEach(feature -> addSkillGrants(feature, true, ids));
        }
        ids.addAll(featSkillPicks(feats));
        return ids;
    }

    // B10: a PROFICIENCY choice whose skill picks grant the proficiency
    // itself. An Expertise choice that requires proficiency does not: two of
    // them must not justify each other.
    public static boolean grantsSkillProficiency(Feature selection) {
        return FeatureTreeOperations.currentType(selection) == SelectionType.PROFICIENCY
                && (selection.getProficiencyCategory() == ProficiencyCategory.SKILL
                        || selection.getSecondProficiencyCategory() == ProficiencyCategory.SKILL)
                && !(selection.getProficiencyLevel() == ProficencyLevel.EXPERTISE && selection.isRequiresProficiency());
    }

    // B2b: the skills the stored feat rows pick in their active choices that
    // grant the proficiency, up to each choice's pick count (as featPickGrants).
    public static Set<Long> featSkillPicks(List<CharacterFeat> rows) {
        Set<Long> ids = new HashSet<>();
        for (CharacterFeat row : rows) {
            if (row.getFeat() == null || row.getPicks().stream().noneMatch(pick -> pick.getSkillDefinition() != null)) {
                continue;
            }
            for (Feature selection : FeatFeatures.activeSelections(row)) {
                if (!grantsSkillProficiency(selection)) {
                    continue;
                }
                row.getPicks().stream()
                        .filter(pick -> (pick.getSkillDefinition() != null || pick.getProficiencyValue() != null)
                                && ActiveFeatureResolver.sameFeature(pick.getSelectionFeature(), selection))
                        .limit(FeatFeatures.picksNeeded(selection))
                        .filter(pick -> pick.getSkillDefinition() != null)
                        .forEach(pick -> ids.add(pick.getSkillDefinition().getId()));
            }
        }
        return ids;
    }

    // P3: the SKILL grants of the sources' active features.
    public static Set<Long> grantedSkillIds(List<Source> sources, PickIndex picks) {
        Set<Long> ids = new HashSet<>();
        for (Source source : sources) {
            ActiveFeatureResolver.activeFeatures(source, picks)
                    .forEach(feature -> addSkillGrants(feature, source.firstClass(), ids));
        }
        return ids;
    }

    private static void addSkillGrants(Feature feature, boolean firstClass, Set<Long> ids) {
        if (feature.getPassives() == null) {
            return;
        }
        for (Passive passive : feature.getPassives()) {
            if (passive.getProficiencyEffects() == null) {
                continue;
            }
            for (ProficiencyEffect effect : passive.getProficiencyEffects()) {
                if (effect.getCategory() == ProficiencyCategory.SKILL && effect.getSkillDefinition() != null
                        && (!effect.isFirstClassOnly() || firstClass)) {
                    ids.add(effect.getSkillDefinition().getId());
                }
            }
        }
    }
}
