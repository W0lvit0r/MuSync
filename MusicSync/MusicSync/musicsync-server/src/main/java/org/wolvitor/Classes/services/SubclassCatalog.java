package org.wolvitor.Classes.services;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.wolvitor.CharacterSheet.repos.CharacterClassEntryRepository;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Classes.repos.SubclassRepository;
import org.wolvitor.Classes.utils.ClassNames;
import org.wolvitor.enums.FeatureKind;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

// Subclasses spec D8-D10, D16: which subclasses a class offers in a
// campaign, and the name rules over that set. Shared by the DM routes, the
// class-entry assignment and the PDF import.
@Component
@RequiredArgsConstructor
public class SubclassCatalog {

    public record EffectiveSubclass(Subclass subclass, boolean inherited) {
    }

    private final SubclassRepository subclassRepository;
    private final CharacterClassRepository characterClassRepository;
    // Cross-module read-only dependency on CharacterSheet (same direction as
    // ClassManagementService's): effectiveSetChangeProblem's rule (c) finds
    // the entries a change would strand.
    private final CharacterClassEntryRepository characterClassEntryRepository;

    public List<Subclass> readable(Long campaignId) {
        List<Subclass> readable = new ArrayList<>(subclassRepository.findByCampaignIdIsNull());
        if (campaignId != null) {
            readable.addAll(subclassRepository.findByCampaignId(campaignId));
        }
        return readable;
    }

    public List<EffectiveSubclass> effectiveSet(CharacterClass cls, Long campaignId) {
        return effectiveSet(cls, campaignId, readable(campaignId));
    }

    public List<EffectiveSubclass> effectiveSet(CharacterClass cls, Long campaignId, List<Subclass> readable) {
        List<EffectiveSubclass> result = new ArrayList<>();
        readable.stream()
                .filter(s -> s.getParentClass().getId().equals(cls.getId()))
                .forEach(s -> result.add(new EffectiveSubclass(s, false)));
        if (!cls.isGlobal() && cls.getReplacesClass() != null && selectionFeature(cls).isPresent()) {
            effectiveSet(cls.getReplacesClass(), campaignId, readable)
                    .forEach(e -> result.add(new EffectiveSubclass(e.subclass(), true)));
        }
        return result;
    }

    public Optional<Feature> selectionFeature(CharacterClass cls) {
        return cls.getFeatures() == null ? Optional.empty() : cls.getFeatures().stream()
                .filter(f -> f.getKind() == FeatureKind.SUBCLASS_SELECTION)
                .findFirst();
    }

    public Optional<ResponseEntity<?>> nameProblem(CharacterClass cls, Long campaignId, String name, Long ownId) {
        String normalized = ClassNames.normalize(name);
        List<Subclass> readable = readable(campaignId);
        List<Subclass> taken = new ArrayList<>(effectiveSet(cls, campaignId, readable).stream()
                .map(EffectiveSubclass::subclass).toList());
        if (cls.isGlobal() && campaignId != null) {
            characterClassRepository.findByCampaignIdAndReplacesClass_Id(campaignId, cls.getId())
                    .ifPresent(replacing -> readable.stream()
                            .filter(s -> s.getParentClass().getId().equals(replacing.getId()))
                            .forEach(taken::add));
        }
        boolean clash = taken.stream()
                .filter(s -> !s.getId().equals(ownId))
                .anyMatch(s -> ClassNames.normalize(s.getName()).equals(normalized));
        if (clash) {
            return Optional.of(ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message",
                    "a subclass named '" + name.trim() + "' already exists for " + cls.getName())));
        }
        return Optional.empty();
    }

    public Optional<EffectiveSubclass> findByName(CharacterClass cls, Long campaignId, String name) {
        String normalized = ClassNames.normalize(name);
        return effectiveSet(cls, campaignId).stream()
                .filter(e -> ClassNames.normalize(e.subclass().getName()).equals(normalized))
                .findFirst();
    }

    // D6: the lowest level a subclass's own (non-OPTION) feature may have --
    // its parent class's Subclass Selection level. A campaign's subclass on a
    // global class is also offered by the campaign's replacing homebrew class
    // (as inherited), so it is checked against that class's own selection
    // level too, whichever is higher.
    public int minimumFeatureLevel(Subclass subclass) {
        CharacterClass parent = subclass.getParentClass();
        int minimum = selectionFeature(parent).map(Feature::getLevel).orElse(1);
        if (parent.isGlobal() && subclass.getCampaignId() != null) {
            Optional<Integer> replacingLevel = characterClassRepository
                    .findByCampaignIdAndReplacesClass_Id(subclass.getCampaignId(), parent.getId())
                    .flatMap(this::selectionFeature)
                    .map(Feature::getLevel);
            if (replacingLevel.isPresent()) {
                minimum = Math.max(minimum, replacingLevel.get());
            }
        }
        return minimum;
    }

    // D13: the lowest top-level feature level over every subclass that cls's
    // Subclass Selection gates -- its own subclasses plus, for a homebrew
    // class replacing a global one, that global class's effective set in the
    // homebrew's campaign (inherited once the homebrew has a selection).
    // Empty when none of them has a feature.
    public Optional<Integer> lowestSubclassFeatureLevel(CharacterClass cls) {
        List<Subclass> gated = new ArrayList<>(subclassRepository.findByParentClass_Id(cls.getId()));
        if (!cls.isGlobal() && cls.getReplacesClass() != null) {
            effectiveSet(cls.getReplacesClass(), cls.getCampaignId())
                    .forEach(e -> gated.add(e.subclass()));
        }
        return gated.stream()
                .filter(s -> s.getFeatures() != null)
                .flatMap(s -> s.getFeatures().stream())
                .map(Feature::getLevel)
                .min(Integer::compare);
    }

    // D13: a class's Subclass Selection can't be removed while subclasses
    // of its own hang off it.
    public boolean hasOwnSubclasses(CharacterClass cls) {
        return subclassRepository.existsByParentClass_Id(cls.getId());
    }

    // Final-review fix (D8-D10, D13): the one check for a change that
    // reshapes a homebrew class's effective set -- a new, changed or cleared
    // replaced class (setReplaces), or removing the Subclass Selection of a
    // class that replaces a global one (removeFeature). prospectiveReplaces
    // and prospectiveSelectionLevel are cls's state AFTER the change; a null
    // selection level means cls would have no Subclass Selection, so it
    // would inherit nothing. Returns the 409 when the prospective set would
    //   (a) hold two subclasses with the same normalized name,
    //   (b) hold a subclass with a feature below the selection level, or
    //   (c) no longer offer a subclass that an entry linked to cls uses.
    public Optional<ResponseEntity<?>> effectiveSetChangeProblem(CharacterClass cls, CharacterClass prospectiveReplaces,
                                                                 Integer prospectiveSelectionLevel) {
        Long campaignId = cls.getCampaignId();
        List<Subclass> readable = readable(campaignId);
        List<Subclass> prospective = new ArrayList<>(readable.stream()
                .filter(s -> s.getParentClass().getId().equals(cls.getId()))
                .toList());
        if (prospectiveReplaces != null && prospectiveSelectionLevel != null) {
            effectiveSet(prospectiveReplaces, campaignId, readable)
                    .forEach(e -> prospective.add(e.subclass()));
        }

        Map<String, Subclass> byName = new HashMap<>();
        for (Subclass subclass : prospective) {
            if (byName.putIfAbsent(ClassNames.normalize(subclass.getName()), subclass) != null) {
                return conflict("changing this would give " + cls.getName() + " two subclasses named '"
                        + subclass.getName() + "'");
            }
        }

        if (prospectiveSelectionLevel != null) {
            for (Subclass subclass : prospective) {
                Optional<Integer> lowest = subclass.getFeatures() == null ? Optional.empty()
                        : subclass.getFeatures().stream().map(Feature::getLevel).min(Integer::compare);
                if (lowest.isPresent() && lowest.get() < prospectiveSelectionLevel) {
                    return conflict("the Subclass Selection is at level " + prospectiveSelectionLevel + " but '"
                            + subclass.getName() + "' has a feature at level " + lowest.get());
                }
            }
        }

        Set<Long> offered = prospective.stream().map(Subclass::getId).collect(Collectors.toSet());
        long stranded = characterClassEntryRepository.findByLinkedClass_IdAndLinkedSubclassIsNotNull(cls.getId())
                .stream()
                .filter(entry -> !offered.contains(entry.getLinkedSubclass().getId()))
                .count();
        if (stranded > 0) {
            return conflict(stranded + " character class " + (stranded == 1 ? "entry uses" : "entries use")
                    + " a subclass " + cls.getName() + " would no longer offer; re-link them first");
        }
        return Optional.empty();
    }

    private static Optional<ResponseEntity<?>> conflict(String message) {
        return Optional.of(ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", message)));
    }
}
