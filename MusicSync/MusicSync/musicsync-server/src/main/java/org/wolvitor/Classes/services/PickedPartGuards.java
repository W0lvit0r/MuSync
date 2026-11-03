package org.wolvitor.Classes.services;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.wolvitor.CharacterSheet.entities.CharacterPick;
import org.wolvitor.CharacterSheet.repos.CharacterFeatRepository;
import org.wolvitor.CharacterSheet.repos.CharacterPickRepository;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.FeatureRoot;
import org.wolvitor.dtos.Classes.FeatureRequestDTO;
import org.wolvitor.dtos.Classes.PickCountRowDTO;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.SelectionType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// The DM guards for a feature tree whose choices characters pick into
// character_picks or fill with a feat row (backgrounds, species, classes,
// subclasses): character_picks cascades from its features and
// character_feats.choice_feature_id is set null, so removing or narrowing a
// picked part would silently delete, unlink or strand the picks. Each check
// returns a 409 or null.
@Component
@RequiredArgsConstructor
public class PickedPartGuards {

    private final CharacterPickRepository characterPickRepository;
    private final CharacterFeatRepository characterFeatRepository;
    private final FeatureTreeOperations featureTree;

    // A part can't go while a pick references it or anything inside it.
    public ResponseEntity<?> removalProblem(FeatureRoot root, Long featureId) {
        Optional<Feature> part = featureTree.findInTree(root, featureId);
        if (part.isEmpty()) {
            return null;
        }
        List<Long> ids = new ArrayList<>();
        collectIds(part.get(), ids);
        if (characterPickRepository.existsBySelectionFeature_IdInOrOptionFeature_IdIn(ids, ids)) {
            return conflict("a character has picked '" + part.get().getName()
                    + "' or something inside it; it can't be deleted");
        }
        // A FEAT choice's pick is a feat row: removing the choice would set its
        // choice_feature_id to null (V39), silently unlinking the feat.
        if (characterFeatRepository.existsByChoiceFeature_IdIn(ids)) {
            return conflict("a character took a feat for '" + part.get().getName()
                    + "' or a choice inside it; it can't be deleted");
        }
        return null;
    }

    private static void collectIds(Feature feature, List<Long> ids) {
        ids.add(feature.getId());
        feature.getOptions().forEach(option -> collectIds(option, ids));
    }

    // An edit may not strand a pick: fewer picks than a character made, or a
    // proficiency pick the new category or allowed list no longer offers. A
    // request the tree would reject anyway (wrong kind, type change, bad
    // Selection fields) is left for its 400.
    public ResponseEntity<?> narrowingProblem(FeatureRoot root, Long featureId, FeatureRequestDTO request) {
        Optional<Feature> existing = featureTree.findInTree(root, featureId);
        if (existing.isEmpty() || existing.get().getKind() != FeatureKind.CHOICE
                || request.getKind() != FeatureKind.CHOICE
                || FeatureTreeOperations.typeChangeProblem(existing.get(), request) != null
                || featureTree.selectionProblem(root, request) != null) {
            return null;
        }
        Feature selection = existing.get();
        List<CharacterPick> picks = characterPickRepository.findBySelectionFeature_Id(selection.getId());
        // The most picks any level allows (a background has a single row).
        int allowedPicks = request.getPickCounts().stream().mapToInt(PickCountRowDTO::getPicks).max().orElse(0);
        Map<Long, Integer> picksByCharacter = new HashMap<>();
        for (CharacterPick pick : picks) {
            int made = picksByCharacter.merge(pick.getCharacter().getId(), 1, Integer::sum);
            if (made > allowedPicks) {
                return conflict("a character made " + made + " picks for '" + selection.getName()
                        + "'; it can't allow fewer");
            }
        }
        if (FeatureTreeOperations.currentType(selection) == SelectionType.PROFICIENCY) {
            for (CharacterPick pick : picks) {
                if (!stillOffered(pick, request)) {
                    String picked = pick.getSkillDefinition() != null
                            ? pick.getSkillDefinition().getName() : pick.getProficiencyValue();
                    return conflict("a character picked '" + picked + "' for '" + selection.getName()
                            + "'; keep it in the allowed list");
                }
            }
        }
        return null;
    }

    // An empty allowed list offers everything of its category.
    private static boolean stillOffered(CharacterPick pick, FeatureRequestDTO request) {
        ProficiencyCategory category = request.getProficiencyCategory();
        if (pick.getSkillDefinition() != null) {
            List<Long> allowed = request.getAllowedSkillIds() == null ? List.of() : request.getAllowedSkillIds();
            return category == ProficiencyCategory.SKILL
                    && (allowed.isEmpty() || allowed.contains(pick.getSkillDefinition().getId()));
        }
        List<String> allowed = request.getAllowedValues() == null ? List.of() : request.getAllowedValues();
        return FeatPrerequisites.isProficiency(category, pick.getProficiencyValue())
                && (allowed.isEmpty() || allowed.contains(pick.getProficiencyValue()));
    }

    private static ResponseEntity<?> conflict(String message) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", message));
    }
}
