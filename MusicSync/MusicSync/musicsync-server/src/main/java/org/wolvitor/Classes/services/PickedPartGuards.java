package org.wolvitor.Classes.services;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.wolvitor.CharacterSheet.derived.ActiveFeatureResolver;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterPick;
import org.wolvitor.CharacterSheet.repos.CharacterFeatRepository;
import org.wolvitor.CharacterSheet.repos.CharacterPickRepository;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.FeatureRoot;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.dtos.Classes.FeatureRequestDTO;
import org.wolvitor.dtos.Classes.PickCountRowDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.SelectionType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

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
    private final FeatPickRules featPickRules;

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

    // A background's choices are level-agnostic (one pickCounts row, every
    // part at level 1), and so is a pick whose class entry is gone: the
    // largest row counts and the level is not checked.
    private static final int ANY_LEVEL = Integer.MAX_VALUE;

    // An edit may not strand a pick: a raise of the choice's level above a
    // picking character's level, fewer picks than a character made at its
    // level, a proficiency pick the new category or allowed list no longer
    // offers, an ability no longer allowed (or repeated without allowRepeat),
    // or a spell the new filter excludes. A FEAT choice's attached feat rows
    // are its picks. A request the tree would reject anyway (wrong kind, type
    // change, bad Selection fields) is left for its 400.
    public ResponseEntity<?> narrowingProblem(FeatureRoot root, Long featureId, FeatureRequestDTO request) {
        Optional<Feature> existing = featureTree.findInTree(root, featureId);
        if (existing.isEmpty() || existing.get().getKind() != FeatureKind.CHOICE
                || request.getKind() != FeatureKind.CHOICE
                || FeatureTreeOperations.typeChangeProblem(existing.get(), request) != null
                || featureTree.selectionProblem(root, request) != null
                // A spellClassId withSpellClass can't resolve is the tree's 400.
                || request.getSpellClassId() != null
                        && featureTree.resolveSpellClass(root, request.getSpellClassId()).isEmpty()) {
            return null;
        }
        Feature selection = existing.get();
        String name = selection.getName();
        List<CharacterPick> picks = characterPickRepository.findBySelectionFeature_Id(selection.getId());
        List<Character> pickers = new ArrayList<>();
        picks.forEach(pick -> pickers.add(pick.getCharacter()));
        characterFeatRepository.findByChoiceFeature_Id(selection.getId())
                .forEach(row -> pickers.add(row.getCharacter()));

        // A nested choice is reached through its picked option, never by its
        // own level (CharacterChoices.collect), so only a top-level one is checked.
        Integer newLevel = request.getLevel();
        if (selection.getParentFeature() == null && newLevel != null && newLevel > selection.getLevel()) {
            for (Character character : pickers) {
                int basis = levelBasis(root, character);
                if (basis != ANY_LEVEL && newLevel > basis) {
                    return conflict("a level " + basis + " character picked '" + name
                            + "'; it can't move above level " + basis);
                }
            }
        }
        Map<Long, Integer> madeByCharacter = new HashMap<>();
        for (Character character : pickers) {
            int made = madeByCharacter.merge(character.getId(), 1, Integer::sum);
            if (made > picksAt(request.getPickCounts(), levelBasis(root, character))) {
                return conflict("a character made " + made + " picks for '" + name + "'; it can't allow fewer");
            }
        }
        SelectionType type = FeatureTreeOperations.currentType(selection);
        if (type == SelectionType.PROFICIENCY) {
            for (CharacterPick pick : picks) {
                if (!stillOffered(pick, request)) {
                    String picked = pick.getSkillDefinition() != null
                            ? pick.getSkillDefinition().getName() : pick.getProficiencyValue();
                    return conflict("a character picked '" + picked + "' for '" + name
                            + "'; keep it in the allowed list");
                }
            }
        }
        if (type == SelectionType.ABILITY) {
            ResponseEntity<?> ability = abilityProblem(picks, request, name);
            if (ability != null) {
                return ability;
            }
        }
        if (type == SelectionType.SPELLS) {
            for (CharacterPick pick : picks) {
                if (pick.getSpell() != null && !spellStillFits(root, pick.getSpell(), request)) {
                    return conflict("a character picked '" + pick.getSpell().getName() + "' for '" + name
                            + "'; the new spell filter would exclude it");
                }
            }
        }
        return null;
    }

    // FeatService.narrowingProblem's ability rule, per character.
    private static ResponseEntity<?> abilityProblem(List<CharacterPick> picks, FeatureRequestDTO request, String name) {
        Set<Ability> allowed = request.getAbilities() == null ? Set.of() : new HashSet<>(request.getAbilities());
        boolean repeat = Boolean.TRUE.equals(request.getAllowRepeat());
        Map<Long, List<Ability>> byCharacter = new LinkedHashMap<>();
        for (CharacterPick pick : picks) {
            if (pick.getAbility() != null) {
                byCharacter.computeIfAbsent(pick.getCharacter().getId(), id -> new ArrayList<>()).add(pick.getAbility());
            }
        }
        for (List<Ability> abilities : byCharacter.values()) {
            for (Ability ability : abilities) {
                if (!allowed.contains(ability)) {
                    return conflict("a character picked " + ability + " for '" + name
                            + "'; keep it in the allowed abilities");
                }
                if (!repeat && abilities.stream().filter(ability::equals).count() > 1) {
                    return conflict("a character picked " + ability + " twice for '" + name
                            + "'; allowRepeat must stay on");
                }
            }
        }
        return null;
    }

    // The editor's spell rule (SpellChoiceRules.fits) against the request:
    // ritual-only, attack-roll-only, then level and class list.
    private boolean spellStillFits(FeatureRoot root, Spell spell, FeatureRequestDTO request) {
        if (Boolean.TRUE.equals(request.getRitualOnly()) && !spell.isRitual()) {
            return false;
        }
        if (Boolean.TRUE.equals(request.getAttackRollOnly()) && !spell.isAttackRoll()) {
            return false;
        }
        return featPickRules.spellPassesFilter(root.getCampaignId(), spell, request.getSpellLevel(),
                request.getSpellClassId());
    }

    // CharacterChoices.picksAt over the request's rows: the row for the
    // highest level reached.
    private static int picksAt(List<PickCountRowDTO> rows, int levelBasis) {
        int picks = 0;
        for (PickCountRowDTO row : rows) {
            if (row.getLevel() <= levelBasis) {
                picks = Math.max(picks, row.getPicks());
            }
        }
        return picks;
    }

    // CharacterChoices' level basis: the class entry's level for a class or
    // subclass choice, the total level for a species one.
    private static int levelBasis(FeatureRoot root, Character character) {
        List<org.wolvitor.CharacterSheet.entities.Class> entries =
                character.getClasses() == null ? List.of() : character.getClasses();
        if (root instanceof CharacterClass cls) {
            return entryLevel(entries, entry -> entry.getLinkedClass() != null
                    && cls.getId().equals(entry.getLinkedClass().getId()));
        }
        if (root instanceof Subclass subclass) {
            return entryLevel(entries, entry -> entry.getLinkedSubclass() != null
                    && subclass.getId().equals(entry.getLinkedSubclass().getId()));
        }
        if (root instanceof Species) {
            return Math.max(1, ActiveFeatureResolver.totalLevel(entries));
        }
        return ANY_LEVEL;
    }

    private static int entryLevel(List<org.wolvitor.CharacterSheet.entities.Class> entries,
                                  Predicate<org.wolvitor.CharacterSheet.entities.Class> owns) {
        return entries.stream().filter(owns).map(org.wolvitor.CharacterSheet.entities.Class::getLevel)
                .filter(java.util.Objects::nonNull).mapToInt(Integer::intValue).max().orElse(ANY_LEVEL);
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
