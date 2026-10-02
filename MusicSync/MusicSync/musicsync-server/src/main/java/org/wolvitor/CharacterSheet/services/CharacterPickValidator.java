package org.wolvitor.CharacterSheet.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.wolvitor.CharacterSheet.derived.CharacterChoices;
import org.wolvitor.CharacterSheet.derived.PickIndex;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.CharacterSheet.repos.SkillDefinitionRepository;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.FeatureSelectionValue;
import org.wolvitor.Classes.services.FeatPrerequisites;
import org.wolvitor.Classes.services.FeatureTreeOperations;
import org.wolvitor.dtos.CharacterSheet.DraftFieldErrorDTO;
import org.wolvitor.dtos.CharacterSheet.PickDraftDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.SelectionType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;

// Character creation B1: the pick rules of the spec's validation table, one
// error per choice (the first failing rule, P8). The messages are mirrored
// verbatim by the frontend (picks.ts validatePicks).
@Component
@RequiredArgsConstructor
public class CharacterPickValidator {

    private static final String CLASS = "CLASS";
    private static final String SPECIES = "SPECIES";

    private static final String UNAVAILABLE = "This choice isn't available.";
    private static final String UNKNOWN_OPTION = "Unknown option.";
    private static final String UNKNOWN_PROFICIENCY = "Unknown proficiency.";
    private static final String NOT_ALLOWED = "Not an allowed pick.";
    private static final String ALREADY_PICKED = "This is already picked.";
    private static final String UNKNOWN_ABILITY = "Unknown ability.";

    private final SkillDefinitionRepository skillDefinitionRepository;

    // sources: the draft's classes, subclasses and species. speciesFeatures only
    // decides the tab of a pick on a choice that isn't open.
    public List<DraftFieldErrorDTO> validate(List<CharacterChoices.Source> sources, List<Feature> speciesFeatures,
                                             List<PickDraftDTO> drafts, Set<Long> proficientBaseline) {
        PickIndex picks = PickIndex.ofDraft(drafts);
        Map<Long, CharacterChoices.OpenChoice> open = new LinkedHashMap<>();
        CharacterChoices.open(sources, picks).forEach(choice -> open.putIfAbsent(choice.selection().getId(), choice));
        // P2: the standard skills are those with a sheet view.
        Set<Long> standardSkills = skillDefinitionRepository.findStandard().stream()
                .map(SkillDefinition::getId).collect(Collectors.toSet());
        Set<Long> speciesFeatureIds = new HashSet<>();
        collectIds(speciesFeatures, speciesFeatureIds);
        Set<Long> granted = CharacterChoices.grantedSkillIds(sources, picks);

        List<DraftFieldErrorDTO> errors = new ArrayList<>();
        for (Long featureId : picks.selectionIds()) {
            int count = picks.optionIds(featureId).size() + picks.values(featureId).size()
                    + picks.skillIds(featureId).size() + picks.abilities(featureId).size();
            if (count == 0) {
                continue; // P7
            }
            CharacterChoices.OpenChoice choice = open.get(featureId);
            String tab = choice == null
                    ? (speciesFeatureIds.contains(featureId) ? SPECIES : CLASS)
                    : (choice.source().owner() == CharacterChoices.Owner.SPECIES ? SPECIES : CLASS);
            String message = choice == null ? UNAVAILABLE
                    : problem(choice, picks, count, standardSkills,
                            () -> proficient(featureId, open, picks, proficientBaseline, granted));
            if (message != null) {
                errors.add(new DraftFieldErrorDTO(tab, "picks[" + featureId + "]", message));
            }
        }
        return errors;
    }

    private static void collectIds(List<Feature> features, Set<Long> ids) {
        if (features == null) {
            return;
        }
        for (Feature feature : features) {
            ids.add(feature.getId());
            collectIds(feature.getOptions(), ids);
        }
    }

    // The first failing rule of an open choice, or null. Each rule is checked
    // for all of the choice's picks before the next rule.
    private static String problem(CharacterChoices.OpenChoice choice, PickIndex picks, int count,
                                  Set<Long> standardSkills, Supplier<Set<Long>> proficient) {
        if (count > choice.allowed()) {
            return "Pick at most " + choice.allowed() + ".";
        }
        Feature selection = choice.selection();
        List<Long> optionIds = picks.optionIds(selection.getId());
        List<String> values = picks.values(selection.getId());
        List<Long> skillIds = picks.skillIds(selection.getId());
        List<String> abilities = picks.abilities(selection.getId());
        if (FeatureTreeOperations.currentType(selection) == SelectionType.ABILITY) {
            return abilityProblem(selection, abilities, !optionIds.isEmpty() || !values.isEmpty() || !skillIds.isEmpty());
        }
        if (FeatureTreeOperations.currentType(selection) == SelectionType.OPTIONS) {
            return optionsProblem(selection, optionIds,
                    !values.isEmpty() || !skillIds.isEmpty() || !abilities.isEmpty());
        }
        if (selection.getProficiencyCategory() == ProficiencyCategory.SKILL) {
            return skillProblem(selection, skillIds,
                    !optionIds.isEmpty() || !values.isEmpty() || !abilities.isEmpty(), standardSkills, proficient);
        }
        return valueProblem(selection, values, !optionIds.isEmpty() || !skillIds.isEmpty() || !abilities.isEmpty());
    }

    // B2a D7: an ability of the choice's list; at most once, or twice with allowRepeat.
    private static String abilityProblem(Feature selection, List<String> abilities, boolean otherPicks) {
        Set<String> known = Arrays.stream(Ability.values()).map(Enum::name).collect(Collectors.toSet());
        if (otherPicks || !known.containsAll(abilities)) {
            return UNKNOWN_ABILITY;
        }
        Set<String> allowed = selection.getSelectionAbilities().stream().map(Enum::name).collect(Collectors.toSet());
        if (!allowed.containsAll(abilities)) {
            return NOT_ALLOWED;
        }
        int most = selection.isAllowRepeat() ? 2 : 1;
        boolean tooOften = abilities.stream().anyMatch(a -> Collections.frequency(abilities, a) > most);
        return tooOften ? ALREADY_PICKED : null;
    }

    private static String optionsProblem(Feature selection, List<Long> optionIds, boolean otherPicks) {
        Set<Long> own = selection.getOptions().stream()
                .filter(option -> option.getKind() == FeatureKind.OPTION)
                .map(Feature::getId).collect(Collectors.toSet());
        if (otherPicks || !own.containsAll(optionIds)) {
            return UNKNOWN_OPTION;
        }
        return hasRepeat(optionIds) ? "This option is already picked." : null;
    }

    private static String skillProblem(Feature selection, List<Long> skillIds, boolean otherPicks,
                                       Set<Long> standardSkills, Supplier<Set<Long>> proficient) {
        if (otherPicks || !standardSkills.containsAll(skillIds)) {
            return UNKNOWN_PROFICIENCY;
        }
        Set<Long> allowed = new HashSet<>();
        for (FeatureSelectionValue row : selection.getAllowedValues()) {
            if (row.getSkillDefinition() != null) {
                allowed.add(row.getSkillDefinition().getId());
            }
        }
        if (!allowed.isEmpty() && !allowed.containsAll(skillIds)) {
            return NOT_ALLOWED;
        }
        if (hasRepeat(skillIds)) {
            return ALREADY_PICKED;
        }
        // B10
        if (selection.getProficiencyLevel() == ProficencyLevel.EXPERTISE && selection.isRequiresProficiency()
                && !proficient.get().containsAll(skillIds)) {
            return "You need proficiency in this skill first.";
        }
        return null;
    }

    private static String valueProblem(Feature selection, List<String> values, boolean otherPicks) {
        ProficiencyCategory category = selection.getProficiencyCategory();
        if (otherPicks || !values.stream().allMatch(value -> FeatPrerequisites.isProficiency(category, value))) {
            return UNKNOWN_PROFICIENCY;
        }
        Set<String> allowed = new HashSet<>();
        for (FeatureSelectionValue row : selection.getAllowedValues()) {
            if (row.getProficiencyValue() != null) {
                allowed.add(row.getProficiencyValue());
            }
        }
        if (!allowed.isEmpty() && !allowed.containsAll(values)) {
            return NOT_ALLOWED;
        }
        return hasRepeat(values) ? ALREADY_PICKED : null;
    }

    private static boolean hasRepeat(List<?> picked) {
        return new HashSet<>(picked).size() != picked.size();
    }

    // P3/B10: the baseline, the SKILL grants of the draft's active features and
    // the skills picked in every other open SKILL choice that grants the
    // proficiency itself. An Expertise choice that requires proficiency does
    // not: two of them must not justify each other.
    private static Set<Long> proficient(Long featureId, Map<Long, CharacterChoices.OpenChoice> open, PickIndex picks,
                                        Set<Long> proficientBaseline, Set<Long> granted) {
        Set<Long> ids = new HashSet<>(granted);
        if (proficientBaseline != null) {
            ids.addAll(proficientBaseline);
        }
        open.forEach((id, choice) -> {
            Feature selection = choice.selection();
            if (!id.equals(featureId)
                    && FeatureTreeOperations.currentType(selection) == SelectionType.PROFICIENCY
                    && selection.getProficiencyCategory() == ProficiencyCategory.SKILL
                    && !(selection.getProficiencyLevel() == ProficencyLevel.EXPERTISE && selection.isRequiresProficiency())) {
                ids.addAll(picks.skillIds(id));
            }
        });
        return ids;
    }
}
