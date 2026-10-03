package org.wolvitor.CharacterSheet.services;

import org.wolvitor.CharacterSheet.derived.PickIndex;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.FeatureSelectionValue;
import org.wolvitor.Classes.services.FeatPrerequisites;
import org.wolvitor.Classes.services.FeatureTreeOperations;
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
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;

// Character creation B1/B2b/B3a: the rules for the picks of one choice, shared by
// the character's own picks (CharacterPickValidator) and a feat's picks
// (CharacterFeatValidator). The messages are mirrored verbatim by the
// frontend (picks.ts validatePicks).
final class PickRules {

    static final String UNAVAILABLE = "This choice isn't available.";
    static final String UNKNOWN_OPTION = "Unknown option.";
    static final String UNKNOWN_PROFICIENCY = "Unknown proficiency.";
    static final String NOT_ALLOWED = "Not an allowed pick.";
    static final String ALREADY_PICKED = "This is already picked.";
    static final String UNKNOWN_ABILITY = "Unknown ability.";

    static final String UNKNOWN_SPELL = "Unknown spell.";

    private PickRules() {
    }

    // B3a: what the rules ask about a draft's spell picks
    // (SpellChoiceRules.check answers for one campaign).
    interface SpellCheck {
        // The campaign can see the spell.
        boolean known(Long spellId);

        // S6: the spell fits the spell choice.
        boolean fits(Feature selection, Long spellId);
    }

    // Every pick of the choice, of any kind.
    static int count(PickIndex picks, Long selectionId) {
        return picks.optionIds(selectionId).size() + picks.values(selectionId).size()
                + picks.skillIds(selectionId).size() + picks.abilities(selectionId).size()
                + picks.spellIds(selectionId).size();
    }

    // Every spell id a draft's picks name, for SpellChoiceRules.check.
    static List<Long> spellIds(List<PickDraftDTO> drafts) {
        List<Long> ids = new ArrayList<>();
        if (drafts != null) {
            for (PickDraftDTO draft : drafts) {
                if (draft != null && draft.getSpellIds() != null) {
                    ids.addAll(draft.getSpellIds());
                }
            }
        }
        return ids;
    }

    // The first failing rule of a choice the picks may be made on, or null
    // (P8). Each rule is checked for all of the choice's picks before the next
    // rule. allowed: the choice's pick count where the picks are made.
    static String problem(Feature selection, int allowed, PickIndex picks, Set<Long> standardSkills,
                          Supplier<Set<Long>> proficient, SpellCheck spells) {
        SelectionType type = FeatureTreeOperations.currentType(selection);
        // B2b P6: a feat is picked in the draft's feats, never here.
        if (type == SelectionType.FEAT) {
            return UNKNOWN_OPTION;
        }
        if (count(picks, selection.getId()) > allowed) {
            return "Pick at most " + allowed + ".";
        }
        List<Long> optionIds = picks.optionIds(selection.getId());
        List<String> values = picks.values(selection.getId());
        List<Long> skillIds = picks.skillIds(selection.getId());
        List<String> abilities = picks.abilities(selection.getId());
        List<Long> spellIds = picks.spellIds(selection.getId());
        if (type == SelectionType.SPELLS) {
            return spellProblem(selection, spellIds,
                    !optionIds.isEmpty() || !values.isEmpty() || !skillIds.isEmpty() || !abilities.isEmpty(), spells);
        }
        if (type == SelectionType.ABILITY) {
            return abilityProblem(selection, abilities,
                    !optionIds.isEmpty() || !values.isEmpty() || !skillIds.isEmpty() || !spellIds.isEmpty());
        }
        if (type == SelectionType.OPTIONS) {
            return optionsProblem(selection, optionIds,
                    !values.isEmpty() || !skillIds.isEmpty() || !abilities.isEmpty() || !spellIds.isEmpty());
        }
        if (selection.getSecondProficiencyCategory() != null) {
            return twoCategoryProblem(selection, skillIds, values,
                    !optionIds.isEmpty() || !abilities.isEmpty() || !spellIds.isEmpty(), standardSkills);
        }
        if (selection.getProficiencyCategory() == ProficiencyCategory.SKILL) {
            return skillProblem(selection, skillIds,
                    !optionIds.isEmpty() || !values.isEmpty() || !abilities.isEmpty() || !spellIds.isEmpty(),
                    standardSkills, proficient);
        }
        return valueProblem(selection, values,
                !optionIds.isEmpty() || !skillIds.isEmpty() || !abilities.isEmpty() || !spellIds.isEmpty());
    }

    // B3a S6: spells the campaign can see, each fitting the choice; no spell twice.
    private static String spellProblem(Feature selection, List<Long> spellIds, boolean otherPicks, SpellCheck spells) {
        if (otherPicks || !spellIds.stream().allMatch(spells::known)) {
            return UNKNOWN_SPELL;
        }
        if (!spellIds.stream().allMatch(id -> spells.fits(selection, id))) {
            return NOT_ALLOWED;
        }
        return hasRepeat(spellIds) ? ALREADY_PICKED : null;
    }

    // B2a D7: an ability of the choice's list; at most once, or twice with
    // allowRepeat. B3a: also a spellcasting ability picked among several.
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

    // B2b F9 (P4): skills (standard ones) when either category is SKILL, values
    // of a non-SKILL category of the two; no allowed list.
    private static String twoCategoryProblem(Feature selection, List<Long> skillIds, List<String> values,
                                             boolean otherPicks, Set<Long> standardSkills) {
        ProficiencyCategory first = selection.getProficiencyCategory();
        ProficiencyCategory second = selection.getSecondProficiencyCategory();
        boolean skills = first == ProficiencyCategory.SKILL || second == ProficiencyCategory.SKILL;
        boolean knownValues = values.stream().allMatch(value ->
                FeatPrerequisites.isProficiency(first, value) || FeatPrerequisites.isProficiency(second, value));
        if (otherPicks || !skills && !skillIds.isEmpty() || !standardSkills.containsAll(skillIds) || !knownValues) {
            return UNKNOWN_PROFICIENCY;
        }
        return hasRepeat(skillIds) || hasRepeat(values) ? ALREADY_PICKED : null;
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
}
