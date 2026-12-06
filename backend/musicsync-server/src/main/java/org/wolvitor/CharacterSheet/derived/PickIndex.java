package org.wolvitor.CharacterSheet.derived;

import org.wolvitor.CharacterSheet.entities.CharacterPick;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.dtos.CharacterSheet.PickDraftDTO;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

// Character creation B1: picks keyed by their selection feature id, each
// list in pick order. Built either from stored rows or from a draft.
public final class PickIndex {

    public static final PickIndex EMPTY = new PickIndex();

    private final Map<Long, List<Long>> options = new HashMap<>();
    private final Map<Long, List<String>> values = new HashMap<>();
    private final Map<Long, List<Long>> skillIds = new HashMap<>();
    private final Map<Long, List<String>> abilities = new HashMap<>();
    private final Map<Long, List<Long>> spellIds = new HashMap<>();
    private final Map<Long, SkillDefinition> skills = new HashMap<>();
    private final Set<Long> selectionIds = new LinkedHashSet<>();

    private PickIndex() {
    }

    // Stored rows in id order; unsaved rows (null id) last. The feature and
    // spell references are lazy proxies: only their ids are read.
    public static PickIndex of(Collection<CharacterPick> picks) {
        PickIndex index = new PickIndex();
        picks.stream()
                .sorted(Comparator.comparing(CharacterPick::getId, Comparator.nullsLast(Comparator.naturalOrder())))
                .forEach(pick -> {
                    Long selectionId = pick.getSelectionFeature().getId();
                    index.selectionIds.add(selectionId);
                    if (pick.getOptionFeature() != null) {
                        index.options.computeIfAbsent(selectionId, k -> new ArrayList<>())
                                .add(pick.getOptionFeature().getId());
                    }
                    if (pick.getProficiencyValue() != null) {
                        index.values.computeIfAbsent(selectionId, k -> new ArrayList<>())
                                .add(pick.getProficiencyValue());
                    }
                    if (pick.getSkillDefinition() != null) {
                        Long skillId = pick.getSkillDefinition().getId();
                        index.skillIds.computeIfAbsent(selectionId, k -> new ArrayList<>()).add(skillId);
                        index.skills.put(skillId, pick.getSkillDefinition());
                    }
                    if (pick.getAbility() != null) {
                        index.abilities.computeIfAbsent(selectionId, k -> new ArrayList<>())
                                .add(pick.getAbility().name());
                    }
                    if (pick.getSpell() != null) {
                        index.spellIds.computeIfAbsent(selectionId, k -> new ArrayList<>())
                                .add(pick.getSpell().getId());
                    }
                });
        return index;
    }

    // Entries of one feature are merged in order. Null-safe throughout.
    public static PickIndex ofDraft(List<PickDraftDTO> picks) {
        PickIndex index = new PickIndex();
        if (picks == null) {
            return index;
        }
        for (PickDraftDTO pick : picks) {
            if (pick == null || pick.getFeatureId() == null) {
                continue;
            }
            Long selectionId = pick.getFeatureId();
            index.selectionIds.add(selectionId);
            if (pick.getOptionIds() != null) {
                index.options.computeIfAbsent(selectionId, k -> new ArrayList<>()).addAll(pick.getOptionIds());
            }
            if (pick.getValues() != null) {
                index.values.computeIfAbsent(selectionId, k -> new ArrayList<>()).addAll(pick.getValues());
            }
            if (pick.getSkillIds() != null) {
                index.skillIds.computeIfAbsent(selectionId, k -> new ArrayList<>()).addAll(pick.getSkillIds());
            }
            if (pick.getAbilities() != null) {
                List<String> names = pick.getAbilities().stream().filter(Objects::nonNull).toList();
                index.abilities.computeIfAbsent(selectionId, k -> new ArrayList<>()).addAll(names);
            }
            if (pick.getSpellIds() != null) {
                index.spellIds.computeIfAbsent(selectionId, k -> new ArrayList<>()).addAll(pick.getSpellIds());
            }
        }
        return index;
    }

    public List<Long> optionIds(Long selectionId) {
        return options.getOrDefault(selectionId, List.of());
    }

    public List<String> values(Long selectionId) {
        return values.getOrDefault(selectionId, List.of());
    }

    public List<Long> skillIds(Long selectionId) {
        return skillIds.getOrDefault(selectionId, List.of());
    }

    // B2a: ability names in pick order; repeats are kept.
    public List<String> abilities(Long selectionId) {
        return abilities.getOrDefault(selectionId, List.of());
    }

    // B3a: spell ids in pick order.
    public List<Long> spellIds(Long selectionId) {
        return spellIds.getOrDefault(selectionId, List.of());
    }

    public boolean hasOptions(Long selectionId) {
        return !optionIds(selectionId).isEmpty();
    }

    // Any value or skill pick at all.
    public boolean hasProficiencies() {
        return values.values().stream().anyMatch(list -> !list.isEmpty())
                || skillIds.values().stream().anyMatch(list -> !list.isEmpty());
    }

    // Any ability pick at all.
    public boolean hasAbilities() {
        return abilities.values().stream().anyMatch(list -> !list.isEmpty());
    }

    // Any spell pick at all.
    public boolean hasSpells() {
        return spellIds.values().stream().anyMatch(list -> !list.isEmpty());
    }

    // Entity-built indexes only; null otherwise.
    public SkillDefinition skill(Long skillId) {
        return skills.get(skillId);
    }

    // In first-appearance order.
    public Set<Long> selectionIds() {
        return selectionIds;
    }
}
