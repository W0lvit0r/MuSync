package org.wolvitor.Classes.services;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.wolvitor.CharacterSheet.repos.CharacterClassEntryRepository;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Classes.repos.SubclassRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.utils.CampaignAuthUtils;
import org.wolvitor.dtos.Classes.FeatureDTO;
import org.wolvitor.dtos.Classes.SubclassDTO;
import org.wolvitor.dtos.Classes.SubclassGroupDTO;
import org.wolvitor.dtos.Classes.SubclassRequestDTO;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// The DM subclass CRUD routes (Subclasses D8-D13, A2), built on
// SubclassCatalog's effective-set and name rules. Task 5 adds
// FeatureTreeOperations for feature/option/action/passive mutation on a
// subclass's own tree.
@Service
@RequiredArgsConstructor
public class SubclassService {

    private final CampaignRepository campaignRepository;
    private final CharacterClassRepository characterClassRepository;
    private final SubclassRepository subclassRepository;
    private final CharacterClassEntryRepository characterClassEntryRepository;
    private final SubclassCatalog catalog;

    public ResponseEntity<?> listGroups(Long campaignId, Long userId) {
        ResponseEntity<?> authError = dmOnly(campaignId, userId);
        if (authError != null) {
            return authError;
        }

        List<CharacterClass> classes = new ArrayList<>(characterClassRepository.findGlobalClasses());
        classes.addAll(characterClassRepository.findByCampaignId(campaignId));
        List<Subclass> readable = catalog.readable(campaignId);

        List<SubclassGroupDTO> groups = classes.stream()
                .map(cls -> catalog.selectionFeature(cls).map(feature -> toGroupDto(cls, feature, campaignId, readable)))
                .filter(Optional::isPresent)
                .map(Optional::get)
                .toList();
        return ResponseEntity.ok(groups);
    }

    public ResponseEntity<?> getSubclass(Long campaignId, Long userId, Long subclassId) {
        ResponseEntity<?> authError = dmOnly(campaignId, userId);
        if (authError != null) {
            return authError;
        }

        Optional<Subclass> found = findReadable(campaignId, subclassId);
        if (found.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(toDto(found.get(), false));
    }

    @Transactional
    public ResponseEntity<?> createSubclass(Long campaignId, Long userId, SubclassRequestDTO request) {
        ResponseEntity<?> authError = dmOnly(campaignId, userId);
        if (authError != null) {
            return authError;
        }
        if (request == null || request.getName() == null || request.getName().isBlank()) {
            return badRequest("name is required");
        }
        if (request.getName().trim().length() > 120) {
            return badRequest("name must be at most 120 characters");
        }
        if (request.getClassId() == null) {
            return badRequest("classId is required");
        }
        Optional<CharacterClass> classOptional = characterClassRepository.findById(request.getClassId())
                .filter(c -> c.isGlobal() || campaignId.equals(c.getCampaignId()));
        if (classOptional.isEmpty()) {
            return badRequest("classId must be a global class or a class of this campaign");
        }
        CharacterClass cls = classOptional.get();
        if (catalog.selectionFeature(cls).isEmpty()) {
            return badRequest(cls.getName() + " has no Subclass Selection feature");
        }
        Optional<ResponseEntity<?>> problem = catalog.nameProblem(cls, campaignId, request.getName(), null);
        if (problem.isPresent()) {
            return problem.get();
        }

        Subclass saved = subclassRepository.save(new Subclass(null, cls, campaignId, request.getName().trim()));
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(saved, false));
    }

    @Transactional
    public ResponseEntity<?> renameSubclass(Long campaignId, Long userId, Long subclassId, SubclassRequestDTO request) {
        ResponseEntity<?> authError = dmOnly(campaignId, userId);
        if (authError != null) {
            return authError;
        }
        if (request == null || request.getName() == null || request.getName().isBlank()) {
            return badRequest("name is required");
        }
        if (request.getName().trim().length() > 120) {
            return badRequest("name must be at most 120 characters");
        }

        Optional<Subclass> found = findWritable(campaignId, subclassId);
        if (found.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Subclass subclass = found.get();

        Optional<ResponseEntity<?>> problem =
                catalog.nameProblem(subclass.getParentClass(), campaignId, request.getName(), subclassId);
        if (problem.isPresent()) {
            return problem.get();
        }

        subclass.setName(request.getName().trim());
        Subclass saved = subclassRepository.save(subclass);
        return ResponseEntity.ok(toDto(saved, false));
    }

    @Transactional
    public ResponseEntity<?> deleteSubclass(Long campaignId, Long userId, Long subclassId) {
        ResponseEntity<?> authError = dmOnly(campaignId, userId);
        if (authError != null) {
            return authError;
        }

        Optional<Subclass> found = findWritable(campaignId, subclassId);
        if (found.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        long users = characterClassEntryRepository.countByLinkedSubclass_Id(subclassId);
        if (users > 0) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message",
                    users + (users == 1 ? " character class entry uses" : " character class entries use")
                            + " this subclass; assign them another subclass first"));
        }
        subclassRepository.delete(found.get());
        return ResponseEntity.ok().build();
    }

    SubclassDTO toDto(Subclass subclass, boolean inherited) {
        List<FeatureDTO> features = subclass.getFeatures() == null ? List.of() : subclass.getFeatures().stream()
                .map(FeatureDtoMapper::toDto)
                .toList();
        return new SubclassDTO(subclass.getId(), subclass.getParentClass().getId(), subclass.getParentClass().getName(),
                subclass.getCampaignId(), subclass.getName(), inherited, features);
    }

    private SubclassGroupDTO toGroupDto(CharacterClass cls, Feature selectionFeature, Long campaignId, List<Subclass> readable) {
        List<SubclassDTO> subclasses = catalog.effectiveSet(cls, campaignId, readable).stream()
                .map(e -> toDto(e.subclass(), e.inherited()))
                .toList();
        return new SubclassGroupDTO(cls.getId(), cls.getName(), cls.getCampaignId(),
                selectionFeature.getName(), selectionFeature.getLevel(), subclasses);
    }

    private ResponseEntity<?> dmOnly(Long campaignId, Long userId) {
        Optional<Campaign> campaign = campaignRepository.findById(campaignId);
        if (campaign.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaign.get(), userId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "only the campaign's DM can access DM-Space"));
        }
        return null;
    }

    Optional<Subclass> findReadable(Long campaignId, Long subclassId) {
        return subclassRepository.findById(subclassId)
                .filter(s -> s.isGlobal() || campaignId.equals(s.getCampaignId()));
    }

    Optional<Subclass> findWritable(Long campaignId, Long subclassId) {
        return subclassRepository.findById(subclassId)
                .filter(s -> campaignId.equals(s.getCampaignId()));
    }

    private ResponseEntity<?> badRequest(String message) {
        return ResponseEntity.badRequest().body(Map.of("message", message));
    }
}
