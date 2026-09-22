package org.wolvitor.Classes.services;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Classes.repos.SubclassRepository;
import org.wolvitor.Classes.utils.ClassNames;
import org.wolvitor.enums.FeatureKind;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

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
}
