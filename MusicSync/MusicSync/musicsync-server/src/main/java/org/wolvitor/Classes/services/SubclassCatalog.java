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
}
