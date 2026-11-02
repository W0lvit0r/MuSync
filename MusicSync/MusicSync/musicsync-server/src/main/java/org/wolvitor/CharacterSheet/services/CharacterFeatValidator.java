package org.wolvitor.CharacterSheet.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.wolvitor.CharacterSheet.derived.CharacterChoices;
import org.wolvitor.CharacterSheet.derived.PickIndex;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterFeat;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.CharacterSheet.repos.SkillDefinitionRepository;
import org.wolvitor.Classes.entities.Feat;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.services.FeatCatalog;
import org.wolvitor.Classes.services.FeatFeatures;
import org.wolvitor.Classes.services.FeatureTreeOperations;
import org.wolvitor.dtos.CharacterSheet.DraftFieldErrorDTO;
import org.wolvitor.dtos.CharacterSheet.FeatDraftDTO;
import org.wolvitor.enums.SelectionType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;

// Character creation B2b: the structural rules of a draft's feats, one error
// per entry (the first failing rule), then one per choice of the entry's own
// picks. Prerequisites are checked once the draft is applied (P1). The
// messages are mirrored verbatim by the frontend.
@Component
@RequiredArgsConstructor
public class CharacterFeatValidator {

    private static final String FEATS = "FEATS";

    private static final String UNKNOWN_FEAT = "Unknown feat.";
    private static final String CHOICE_TAKEN = "This choice already has a feat.";
    private static final String ONLY_ONCE = "This feat can only be taken once.";
    private static final String NOT_ATTACHED = "Attach this feat to a choice.";

    private final FeatCatalog featCatalog;
    private final SkillDefinitionRepository skillDefinitionRepository;
    private final SpellChoiceRules spellChoiceRules;

    // The entry's catalogue feat; null for a kept PDF row without one (P10).
    // kept: the entry is a stored row that keeps its feat.
    private record Known(Feat feat, boolean kept) {
    }

    // stored: the character being updated, null on create. sources and picks:
    // the draft's, which decide the open FEAT choices.
    public List<DraftFieldErrorDTO> validate(Long campaignId, List<FeatDraftDTO> feats, Character stored,
                                             List<CharacterChoices.Source> sources, PickIndex picks) {
        return validate(campaignId, feats, stored, sources, picks, Set.of());
    }

    // proficientBaseline: as for the character's own picks (P3), including
    // the skills the draft's feats pick (skillPicks). An Expertise choice
    // that requires proficiency never adds its own picks to it.
    public List<DraftFieldErrorDTO> validate(Long campaignId, List<FeatDraftDTO> feats, Character stored,
                                             List<CharacterChoices.Source> sources, PickIndex picks,
                                             Set<Long> proficientBaseline) {
        List<DraftFieldErrorDTO> errors = new ArrayList<>();
        if (feats == null || feats.isEmpty()) {
            return errors;
        }
        Set<Long> openFeatChoices = openFeatChoices(sources, picks);
        // Asked only by an Expertise choice that requires proficiency.
        Supplier<Set<Long>> proficient = () -> CharacterPickValidator.proficient(sources, picks, proficientBaseline);
        Map<Long, CharacterFeat> storedRows = new HashMap<>();
        if (stored != null) {
            stored.getFeats().stream().filter(row -> row.getId() != null)
                    .forEach(row -> storedRows.put(row.getId(), row));
        }
        boolean nativeCharacter = stored == null || !stored.isImported();

        List<Optional<Known>> resolved = feats.stream().map(entry -> known(campaignId, entry, storedRows)).toList();
        // A new feat clashes with every kept row of the same feat, wherever it
        // stands in the list, and with earlier new entries.
        Set<Long> keptFeats = new HashSet<>();
        resolved.forEach(known -> known.filter(k -> k.kept() && k.feat() != null)
                .ifPresent(k -> keptFeats.add(k.feat().getId())));
        Set<Long> usedChoices = new HashSet<>();
        Set<Long> newFeats = new HashSet<>();
        Set<Long> standardSkills = null;
        // B3a: the spells every entry's picks name, loaded once.
        List<Long> spellIds = new ArrayList<>();
        feats.stream().filter(Objects::nonNull).forEach(entry -> spellIds.addAll(PickRules.spellIds(entry.getPicks())));
        PickRules.SpellCheck spells = spellChoiceRules.check(campaignId, spellIds);
        for (int i = 0; i < feats.size(); i++) {
            FeatDraftDTO entry = feats.get(i);
            String field = "feats[" + i + "]";
            Optional<Known> known = resolved.get(i);
            if (known.isEmpty()) {
                errors.add(new DraftFieldErrorDTO(FEATS, field, UNKNOWN_FEAT));
                continue;
            }
            Feat feat = known.get().feat();
            Long choiceId = entry.getChoiceFeatureId();
            String message = null;
            if (choiceId != null && !openFeatChoices.contains(choiceId)) {
                message = PickRules.UNAVAILABLE;
            } else if (choiceId != null && usedChoices.contains(choiceId)) {
                message = CHOICE_TAKEN;
            } else if (feat != null && !known.get().kept() && !feat.isRepeatable()
                    && (keptFeats.contains(feat.getId()) || newFeats.contains(feat.getId()))) {
                // Only a feat new in this save: two kept PDF rows of one feat stay saveable.
                message = ONLY_ONCE;
            } else if (choiceId == null && nativeCharacter) {
                message = NOT_ATTACHED;
            }
            if (choiceId != null) {
                usedChoices.add(choiceId);
            }
            if (feat != null && !known.get().kept()) {
                newFeats.add(feat.getId());
            }
            if (message != null) {
                errors.add(new DraftFieldErrorDTO(FEATS, field, message));
                continue;
            }

            PickIndex own = PickIndex.ofDraft(entry.getPicks());
            Map<Long, Feature> active = new HashMap<>();
            if (feat != null) {
                FeatFeatures.draftSelections(feat, own).forEach(selection -> active.putIfAbsent(selection.getId(), selection));
            }
            for (Long selectionId : own.selectionIds()) {
                if (PickRules.count(own, selectionId) == 0) {
                    continue; // P7 of B1
                }
                Feature selection = active.get(selectionId);
                String problem;
                if (selection == null || !FeatFeatures.draftPickable(selection)) {
                    problem = PickRules.UNAVAILABLE;
                } else {
                    if (standardSkills == null) {
                        standardSkills = skillDefinitionRepository.findStandard().stream()
                                .map(SkillDefinition::getId).collect(Collectors.toSet());
                    }
                    problem = PickRules.problem(selection, FeatFeatures.picksNeeded(selection), own, standardSkills,
                            proficient, spells);
                }
                if (problem != null) {
                    errors.add(new DraftFieldErrorDTO(FEATS, field + ".picks[" + selectionId + "]", problem));
                }
            }
        }
        return errors;
    }

    // B2b: the skills the saved character's feats pick in choices that grant
    // the proficiency (CharacterChoices.grantsSkillProficiency) -- those of
    // the draft's catalogue entries that are unattached or on an open FEAT
    // choice, a kept row's stored ones when its entry's picks are null; the
    // stored active feats' when the draft's feats are null.
    public Set<Long> skillPicks(Long campaignId, List<FeatDraftDTO> feats, Character stored,
                                List<CharacterChoices.Source> sources, PickIndex picks) {
        if (feats == null) {
            return stored == null ? Set.of() : CharacterChoices.featSkillPicks(CharacterChoices.activeFeats(stored));
        }
        Set<Long> ids = new HashSet<>();
        Set<Long> openFeatChoices = null;
        for (FeatDraftDTO entry : feats) {
            if (entry == null || entry.getFeatId() == null) {
                continue;
            }
            if (entry.getChoiceFeatureId() != null) {
                if (openFeatChoices == null) {
                    openFeatChoices = openFeatChoices(sources, picks);
                }
                if (!openFeatChoices.contains(entry.getChoiceFeatureId())) {
                    continue;
                }
            }
            CharacterFeat row = keptRow(entry, stored);
            if (entry.getPicks() == null && row != null) {
                ids.addAll(CharacterChoices.featSkillPicks(List.of(row)));
                continue;
            }
            PickIndex own = PickIndex.ofDraft(entry.getPicks());
            featCatalog.findVisible(campaignId, entry.getFeatId()).ifPresent(feat ->
                    FeatFeatures.draftSelections(feat, own).stream()
                            .filter(CharacterChoices::grantsSkillProficiency)
                            .forEach(selection -> ids.addAll(own.skillIds(selection.getId()))));
        }
        return ids;
    }

    // Part C2 P5: the skills and tools the saved character's feats grant or
    // pick; the same entries as skillPicks.
    BackgroundDraftRules.Held backgroundDuplicateSources(Long campaignId, List<FeatDraftDTO> feats, Character stored,
                                                         List<CharacterChoices.Source> sources, PickIndex picks) {
        if (feats == null) {
            return stored == null ? BackgroundDraftRules.Held.NONE
                    : BackgroundDraftRules.storedFeats(CharacterChoices.activeFeats(stored));
        }
        BackgroundDraftRules.Held held = BackgroundDraftRules.Held.empty();
        Set<Long> openFeatChoices = openFeatChoices(sources, picks);
        for (FeatDraftDTO entry : feats) {
            if (entry == null || entry.getFeatId() == null
                    || entry.getChoiceFeatureId() != null && !openFeatChoices.contains(entry.getChoiceFeatureId())) {
                continue;
            }
            CharacterFeat row = keptRow(entry, stored);
            if (entry.getPicks() == null && row != null) {
                held.add(BackgroundDraftRules.storedFeats(List.of(row)));
                continue;
            }
            featCatalog.findVisible(campaignId, entry.getFeatId()).ifPresent(feat ->
                    held.add(BackgroundDraftRules.draftFeat(feat, PickIndex.ofDraft(entry.getPicks()))));
        }
        return held;
    }

    // The stored row the entry keeps with its feat, or null.
    private static CharacterFeat keptRow(FeatDraftDTO entry, Character stored) {
        if (entry.getId() == null || stored == null) {
            return null;
        }
        return stored.getFeats().stream()
                .filter(row -> entry.getId().equals(row.getId()) && row.getFeat() != null
                        && entry.getFeatId().equals(row.getFeat().getId()))
                .findFirst().orElse(null);
    }

    private static Set<Long> openFeatChoices(List<CharacterChoices.Source> sources, PickIndex picks) {
        return CharacterChoices.open(sources, picks).stream()
                .map(CharacterChoices.OpenChoice::selection)
                .filter(selection -> FeatureTreeOperations.currentType(selection) == SelectionType.FEAT)
                .map(Feature::getId).collect(Collectors.toSet());
    }

    // Rule 1: a row id names a row of the stored character; a stored row
    // without a catalogue feat can only be kept as it is, without featId
    // (P10); a featId names a feat the campaign can see. The row's feat is a
    // lazy proxy: only its id is read.
    private Optional<Known> known(Long campaignId, FeatDraftDTO entry, Map<Long, CharacterFeat> storedRows) {
        if (entry == null) {
            return Optional.empty();
        }
        CharacterFeat row = null;
        if (entry.getId() != null) {
            row = storedRows.get(entry.getId());
            if (row == null) {
                return Optional.empty();
            }
        }
        boolean unlinkedRow = row != null && row.getFeat() == null;
        if (entry.getFeatId() == null || unlinkedRow) {
            return entry.getFeatId() == null && unlinkedRow ? Optional.of(new Known(null, true)) : Optional.empty();
        }
        boolean kept = row != null && entry.getFeatId().equals(row.getFeat().getId());
        return featCatalog.findVisible(campaignId, entry.getFeatId()).map(feat -> new Known(feat, kept));
    }
}
