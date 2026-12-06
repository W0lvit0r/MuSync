package org.wolvitor.CharacterSheet.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.wolvitor.CharacterSheet.derived.CharacterChoices;
import org.wolvitor.CharacterSheet.derived.PickIndex;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.CharacterSheet.repos.SkillDefinitionRepository;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.services.FeatureTreeOperations;
import org.wolvitor.dtos.CharacterSheet.DraftFieldErrorDTO;
import org.wolvitor.dtos.CharacterSheet.PickDraftDTO;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.SelectionType;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

// Character creation B1/B3a: the character's own picks, one error per choice
// (the first failing rule of PickRules, P8).
@Component
@RequiredArgsConstructor
public class CharacterPickValidator {

    private static final String CLASS = "CLASS";
    private static final String SPECIES = "SPECIES";
    private static final String BACKGROUND = "BACKGROUND";

    private final SkillDefinitionRepository skillDefinitionRepository;
    private final SpellChoiceRules spellChoiceRules;

    // sources: the draft's classes, subclasses and species. speciesFeatures only
    // decides the tab of a pick on a choice that isn't open. campaignId: whose
    // spells and class spell lists a spell pick is checked against (B3a).
    public List<DraftFieldErrorDTO> validate(Long campaignId, List<CharacterChoices.Source> sources,
                                             List<Feature> speciesFeatures, List<PickDraftDTO> drafts,
                                             Set<Long> proficientBaseline) {
        return validate(campaignId, sources, speciesFeatures, List.of(), drafts, proficientBaseline);
    }

    // Part C2: backgroundFeatures, of the draft's background, only decide the
    // tab of a pick on a choice that isn't open, as speciesFeatures do.
    public List<DraftFieldErrorDTO> validate(Long campaignId, List<CharacterChoices.Source> sources,
                                             List<Feature> speciesFeatures, List<Feature> backgroundFeatures,
                                             List<PickDraftDTO> drafts, Set<Long> proficientBaseline) {
        PickIndex picks = PickIndex.ofDraft(drafts);
        Map<Long, CharacterChoices.OpenChoice> open = new LinkedHashMap<>();
        CharacterChoices.open(sources, picks).forEach(choice -> open.putIfAbsent(choice.selection().getId(), choice));
        // P2: the standard skills are those with a sheet view.
        Set<Long> standardSkills = skillDefinitionRepository.findStandard().stream()
                .map(SkillDefinition::getId).collect(Collectors.toSet());
        Set<Long> speciesFeatureIds = new HashSet<>();
        collectIds(speciesFeatures, speciesFeatureIds);
        Set<Long> backgroundFeatureIds = new HashSet<>();
        collectIds(backgroundFeatures, backgroundFeatureIds);
        Set<Long> granted = CharacterChoices.grantedSkillIds(sources, picks);
        PickRules.SpellCheck spells = spellChoiceRules.check(campaignId, PickRules.spellIds(drafts));

        List<DraftFieldErrorDTO> errors = new ArrayList<>();
        for (Long featureId : picks.selectionIds()) {
            if (PickRules.count(picks, featureId) == 0) {
                continue; // P7
            }
            CharacterChoices.OpenChoice choice = open.get(featureId);
            String tab = choice == null
                    ? (speciesFeatureIds.contains(featureId) ? SPECIES
                            : backgroundFeatureIds.contains(featureId) ? BACKGROUND : CLASS)
                    : switch (choice.source().owner()) {
                        case SPECIES -> SPECIES;
                        case BACKGROUND -> BACKGROUND;
                        case CLASS -> CLASS;
                    };
            String message = choice == null ? PickRules.UNAVAILABLE
                    : PickRules.problem(choice.selection(), choice.allowed(), picks, standardSkills,
                            () -> proficient(featureId, open, picks, proficientBaseline, granted), spells);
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

    // B2b: the same set for a feat's Expertise choice (CharacterFeatValidator),
    // which is never one of the open choices.
    static Set<Long> proficient(List<CharacterChoices.Source> sources, PickIndex picks, Set<Long> proficientBaseline) {
        Map<Long, CharacterChoices.OpenChoice> open = new LinkedHashMap<>();
        CharacterChoices.open(sources, picks).forEach(choice -> open.putIfAbsent(choice.selection().getId(), choice));
        return proficient(null, open, picks, proficientBaseline, CharacterChoices.grantedSkillIds(sources, picks));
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
