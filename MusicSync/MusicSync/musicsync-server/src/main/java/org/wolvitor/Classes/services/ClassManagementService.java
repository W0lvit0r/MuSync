package org.wolvitor.Classes.services;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.wolvitor.Classes.entities.Action;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Damage;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.repos.ActionRepository;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Classes.repos.FeatureRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.utils.CampaignAuthUtils;
import org.wolvitor.dtos.Classes.ActionDTO;
import org.wolvitor.dtos.Classes.ClassDTO;
import org.wolvitor.dtos.Classes.ClassRequestDTO;
import org.wolvitor.dtos.Classes.DamageDTO;
import org.wolvitor.dtos.Classes.FeatureDTO;
import org.wolvitor.dtos.Classes.FeatureRequestDTO;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ClassManagementService {

    private final CharacterClassRepository characterClassRepository;
    private final FeatureRepository featureRepository;
    private final ActionRepository actionRepository;
    private final CampaignRepository campaignRepository;

    public ResponseEntity<?> listClasses(Long campaignId, Long userId) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can access DM-Space");
        }

        List<ClassDTO> dtos = characterClassRepository.findByCampaignId(campaignId).stream()
                .map(this::toDto)
                .toList();
        return ResponseEntity.ok(dtos);
    }

    public ResponseEntity<?> getClass(Long campaignId, Long userId, Long classId) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can access DM-Space");
        }

        Optional<CharacterClass> classOptional = findInCampaign(campaignId, classId);
        if (classOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(toDto(classOptional.get()));
    }

    public ResponseEntity<?> createClass(Long campaignId, Long userId, ClassRequestDTO request) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can create classes");
        }
        if (request.getName() == null || request.getName().isBlank()) {
            return badRequest("name is required");
        }
        if (characterClassRepository.existsByCampaignIdAndNameIgnoreCase(campaignId, request.getName())) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "a class named '" + request.getName() + "' already exists in this campaign"));
        }

        CharacterClass entity = new CharacterClass(null, campaignId, request.getName(), new ArrayList<>());
        CharacterClass saved = characterClassRepository.save(entity);
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(saved));
    }

    public ResponseEntity<?> renameClass(Long campaignId, Long userId, Long classId, ClassRequestDTO request) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can rename classes");
        }
        if (request.getName() == null || request.getName().isBlank()) {
            return badRequest("name is required");
        }

        Optional<CharacterClass> classOptional = findInCampaign(campaignId, classId);
        if (classOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!classOptional.get().getName().equalsIgnoreCase(request.getName())
                && characterClassRepository.existsByCampaignIdAndNameIgnoreCase(campaignId, request.getName())) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "a class named '" + request.getName() + "' already exists in this campaign"));
        }

        CharacterClass entity = classOptional.get();
        entity.setName(request.getName());
        CharacterClass saved = characterClassRepository.save(entity);
        return ResponseEntity.ok(toDto(saved));
    }

    public ResponseEntity<?> deleteClass(Long campaignId, Long userId, Long classId) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can delete classes");
        }

        Optional<CharacterClass> classOptional = findInCampaign(campaignId, classId);
        if (classOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        // orphanRemoval=true on CharacterClass.features (and Feature.actions,
        // Action.damages) cascades this delete all the way down.
        characterClassRepository.delete(classOptional.get());
        return ResponseEntity.ok().build();
    }

    public ResponseEntity<?> addFeature(Long campaignId, Long userId, Long classId, FeatureRequestDTO request) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can add features");
        }
        ResponseEntity<?> validation = validateFeatureRequest(request);
        if (validation != null) {
            return validation;
        }

        Optional<CharacterClass> classOptional = findInCampaign(campaignId, classId);
        if (classOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        CharacterClass characterClass = classOptional.get();

        Feature feature = new Feature(null, characterClass, request.getLevel(), request.getDescription(),
                request.getMaxUses(), request.getRegainAt(), new ArrayList<>());
        Feature saved = featureRepository.save(feature);
        characterClass.getFeatures().add(saved);

        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(characterClass));
    }

    public ResponseEntity<?> editFeature(Long campaignId, Long userId, Long classId, Long featureId, FeatureRequestDTO request) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can edit features");
        }
        ResponseEntity<?> validation = validateFeatureRequest(request);
        if (validation != null) {
            return validation;
        }

        Optional<CharacterClass> classOptional = findInCampaign(campaignId, classId);
        if (classOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        CharacterClass characterClass = classOptional.get();
        Optional<Feature> featureOptional = findFeatureInClass(characterClass, featureId);
        if (featureOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        Feature feature = featureOptional.get();
        feature.setLevel(request.getLevel());
        feature.setDescription(request.getDescription());
        feature.setMaxUses(request.getMaxUses());
        feature.setRegainAt(request.getRegainAt());
        featureRepository.save(feature);

        return ResponseEntity.ok(toDto(characterClass));
    }

    public ResponseEntity<?> removeFeature(Long campaignId, Long userId, Long classId, Long featureId) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), userId)) {
            return forbidden("only the campaign's DM can remove features");
        }

        Optional<CharacterClass> classOptional = findInCampaign(campaignId, classId);
        if (classOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        CharacterClass characterClass = classOptional.get();
        Optional<Feature> featureOptional = findFeatureInClass(characterClass, featureId);
        if (featureOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        // orphanRemoval=true on CharacterClass.features deletes the row (and,
        // via Feature.actions' own orphanRemoval, every Action/Damage beneath
        // it) once it's removed from this collection and the class is saved.
        characterClass.getFeatures().remove(featureOptional.get());
        characterClassRepository.save(characterClass);

        return ResponseEntity.ok(toDto(characterClass));
    }

    private Optional<Feature> findFeatureInClass(CharacterClass characterClass, Long featureId) {
        return characterClass.getFeatures().stream()
                .filter(f -> f.getId().equals(featureId))
                .findFirst();
    }

    private ResponseEntity<?> validateFeatureRequest(FeatureRequestDTO request) {
        if (request.getLevel() == null || request.getLevel() < 1) {
            return badRequest("level must be a positive integer");
        }
        if (request.getDescription() == null || request.getDescription().isBlank()) {
            return badRequest("description is required");
        }
        if (request.getMaxUses() != null && request.getRegainAt() == null) {
            return badRequest("regainAt is required when maxUses is set");
        }
        if (request.getMaxUses() == null && request.getRegainAt() != null) {
            return badRequest("maxUses is required when regainAt is set");
        }
        if (request.getMaxUses() != null && request.getMaxUses() < 1) {
            return badRequest("maxUses must be a positive integer");
        }
        return null;
    }

    Optional<CharacterClass> findInCampaign(Long campaignId, Long classId) {
        return characterClassRepository.findById(classId)
                .filter(c -> c.getCampaignId().equals(campaignId));
    }

    ClassDTO toDto(CharacterClass entity) {
        List<FeatureDTO> features = entity.getFeatures() == null ? List.of() : entity.getFeatures().stream()
                .map(this::toDto)
                .toList();
        return new ClassDTO(entity.getId(), entity.getCampaignId(), entity.getName(), features);
    }

    FeatureDTO toDto(Feature entity) {
        List<ActionDTO> actions = entity.getActions() == null ? List.of() : entity.getActions().stream()
                .map(this::toDto)
                .toList();
        return new FeatureDTO(entity.getId(), entity.getLevel(), entity.getDescription(), entity.getMaxUses(), entity.getRegainAt(), actions);
    }

    ActionDTO toDto(Action entity) {
        List<DamageDTO> damages = entity.getDamages() == null ? List.of() : entity.getDamages().stream()
                .map(this::toDto)
                .toList();
        Long parentActionId = entity.getParentAction() == null ? null : entity.getParentAction().getId();
        return new ActionDTO(entity.getId(), entity.getActionType(), entity.isAttack(), entity.getDescription(),
                parentActionId, entity.getMainAbility(), entity.getRange(), entity.getDurationAmount(), entity.getDurationUnit(), damages);
    }

    DamageDTO toDto(Damage entity) {
        return new DamageDTO(entity.getId(), entity.getDie(), entity.getAmount(), entity.getBaseDamage(), entity.getDamageType());
    }

    private ResponseEntity<?> badRequest(String message) {
        return ResponseEntity.badRequest().body(Map.of("message", message));
    }

    private ResponseEntity<?> forbidden(String message) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", message));
    }
}
