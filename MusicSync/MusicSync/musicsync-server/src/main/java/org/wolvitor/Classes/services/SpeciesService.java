package org.wolvitor.Classes.services;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.wolvitor.CharacterSheet.repos.CharacterRepository;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.Classes.repos.SpeciesRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.utils.CampaignAuthUtils;
import org.wolvitor.dtos.Classes.ActionRequestDTO;
import org.wolvitor.dtos.Classes.EffectRequestDTO;
import org.wolvitor.dtos.Classes.FeatureDTO;
import org.wolvitor.dtos.Classes.FeatureRequestDTO;
import org.wolvitor.dtos.Classes.OptionRequestDTO;
import org.wolvitor.dtos.Classes.PassiveRequestDTO;
import org.wolvitor.dtos.Species.SpeciesDTO;
import org.wolvitor.dtos.Species.SpeciesRequestDTO;
import org.wolvitor.enums.EffectType;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;

// The DM species routes (species D2-D7, D12; A4-A6), built on
// SpeciesCatalog's visibility, leaf and name rules.
@Service
@RequiredArgsConstructor
public class SpeciesService {

    private final CampaignRepository campaignRepository;
    private final SpeciesRepository speciesRepository;
    private final CharacterRepository characterRepository;
    private final SpeciesCatalog catalog;
    private final FeatureTreeOperations featureTree;
    private final PickedPartGuards pickedPartGuards;
    private final ActionPassiveRules actionPassiveRules;

    public ResponseEntity<?> listTree(Long campaignId, Long userId) {
        ResponseEntity<?> authError = dmOnly(campaignId, userId);
        if (authError != null) {
            return authError;
        }
        List<SpeciesDTO> tree = catalog.visible(campaignId).stream()
                .filter(s -> s.getParent() == null)
                .map(s -> toDto(s, campaignId))
                .toList();
        return ResponseEntity.ok(tree);
    }

    public ResponseEntity<?> getSpecies(Long campaignId, Long userId, Long speciesId) {
        ResponseEntity<?> authError = dmOnly(campaignId, userId);
        if (authError != null) {
            return authError;
        }
        Optional<Species> found = catalog.findVisible(campaignId, speciesId);
        if (found.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(toDto(found.get(), campaignId));
    }

    @Transactional
    public ResponseEntity<?> createSpecies(Long campaignId, Long userId, SpeciesRequestDTO request) {
        ResponseEntity<?> authError = dmOnly(campaignId, userId);
        if (authError != null) {
            return authError;
        }
        ResponseEntity<?> nameError = validateName(request);
        if (nameError != null) {
            return nameError;
        }

        Species parent = null;
        if (request.getParentId() != null) {
            Optional<Species> parentOptional = catalog.findVisible(campaignId, request.getParentId());
            if (parentOptional.isEmpty()) {
                return badRequest("parentId must be a global species or a species of this campaign");
            }
            parent = parentOptional.get();
            ResponseEntity<?> parentError = parentProblem(parent);
            if (parentError != null) {
                return parentError;
            }
        }
        Optional<ResponseEntity<?>> nameClash = catalog.nameProblem(campaignId, request.getName(), null);
        if (nameClash.isPresent()) {
            return nameClash.get();
        }

        Species species = new Species(null, campaignId, parent, request.getName().trim());
        species.setDescription(request.getDescription());
        // A6: a null field on a subspecies starts as a copy of the parent's.
        species.setCreatureType(request.getCreatureType() == null && parent != null
                ? parent.getCreatureType() : request.getCreatureType());
        species.setSizes(requestedOrInherited(request.getSizes(), parent == null ? null : parent.getSizes()));
        species.setSpellcastingAbilities(requestedOrInherited(request.getSpellcastingAbilities(),
                parent == null ? null : parent.getSpellcastingAbilities()));
        Species saved = speciesRepository.save(species);
        if (parent != null) {
            parent.getSubspecies().add(saved);
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(saved, campaignId));
    }

    @Transactional
    public ResponseEntity<?> updateSpecies(Long campaignId, Long userId, Long speciesId, SpeciesRequestDTO request) {
        ResponseEntity<?> authError = dmOnly(campaignId, userId);
        if (authError != null) {
            return authError;
        }
        ResponseEntity<?> nameError = validateName(request);
        if (nameError != null) {
            return nameError;
        }
        // A5: a full replace; a missing list would silently wipe it.
        if (request.getSizes() == null || request.getSpellcastingAbilities() == null) {
            return badRequest("sizes and spellcastingAbilities are required; send [] for none");
        }
        Optional<Species> found = catalog.findWritable(campaignId, speciesId);
        if (found.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Optional<ResponseEntity<?>> nameClash = catalog.nameProblem(campaignId, request.getName(), speciesId);
        if (nameClash.isPresent()) {
            return nameClash.get();
        }

        Species species = found.get();
        species.setName(request.getName().trim());
        species.setDescription(request.getDescription());
        species.setCreatureType(request.getCreatureType());
        species.getSizes().clear();
        species.getSizes().addAll(request.getSizes());
        species.getSpellcastingAbilities().clear();
        species.getSpellcastingAbilities().addAll(request.getSpellcastingAbilities());
        return ResponseEntity.ok(toDto(speciesRepository.save(species), campaignId));
    }

    @Transactional
    public ResponseEntity<?> deleteSpecies(Long campaignId, Long userId, Long speciesId) {
        ResponseEntity<?> authError = dmOnly(campaignId, userId);
        if (authError != null) {
            return authError;
        }
        Optional<Species> found = catalog.findWritable(campaignId, speciesId);
        if (found.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Species species = found.get();
        // D12.
        long users = characterRepository.countByLinkedSpecies_Id(speciesId);
        if (users > 0) {
            return conflict(users + (users == 1 ? " character is" : " characters are")
                    + " linked to " + species.getName() + "; link them to another species first");
        }
        if (!SpeciesCatalog.isLeaf(species)) {
            return conflict(species.getName() + " has subspecies; delete them first");
        }
        if (species.getParent() != null) {
            species.getParent().getSubspecies().remove(species);
        }
        speciesRepository.delete(species);
        return ResponseEntity.ok().build();
    }

    // --- The species' own feature tree: SubclassService's tree routes with
    // subclassId replaced by speciesId. A global or another campaign's
    // species is a 404; a parent species gets no features (D3). ---

    @Transactional
    public ResponseEntity<?> addFeature(Long campaignId, Long userId, Long speciesId, FeatureRequestDTO request) {
        return onWritable(campaignId, userId, speciesId, HttpStatus.CREATED,
                () -> featureTree.validateFeatureRequest(request),
                species -> SpeciesCatalog.isLeaf(species)
                        ? featureTree.addFeature(species, request)
                        : badRequest("a parent species has no features; add them to one of its subspecies"));
    }

    @Transactional
    public ResponseEntity<?> editFeature(Long campaignId, Long userId, Long speciesId, Long featureId,
                                         FeatureRequestDTO request) {
        return onWritable(campaignId, userId, speciesId, HttpStatus.OK,
                () -> featureTree.validateFeatureRequest(request),
                species -> {
                    ResponseEntity<?> narrowing = pickedPartGuards.narrowingProblem(species, featureId, request);
                    return narrowing != null ? narrowing : featureTree.editFeature(species, featureId, request);
                });
    }

    // A picked part, or one holding a picked option, can't go: character_picks
    // would cascade, silently deleting the characters' picks.
    @Transactional
    public ResponseEntity<?> removeFeature(Long campaignId, Long userId, Long speciesId, Long featureId) {
        return onWritable(campaignId, userId, speciesId, HttpStatus.OK, () -> null,
                species -> {
                    ResponseEntity<?> picked = pickedPartGuards.removalProblem(species, featureId);
                    return picked != null ? picked : featureTree.removeFeature(species, featureId);
                });
    }

    @Transactional
    public ResponseEntity<?> addOption(Long campaignId, Long userId, Long speciesId, Long choiceId,
                                       OptionRequestDTO request) {
        return onWritable(campaignId, userId, speciesId, HttpStatus.CREATED, () -> null,
                species -> featureTree.addOption(species, choiceId, request));
    }

    @Transactional
    public ResponseEntity<?> addAction(Long campaignId, Long userId, Long speciesId, Long featureId,
                                       ActionRequestDTO request) {
        return onWritable(campaignId, userId, speciesId, HttpStatus.CREATED, () -> null,
                species -> featureTree.addAction(species, featureId, request));
    }

    @Transactional
    public ResponseEntity<?> editAction(Long campaignId, Long userId, Long speciesId, Long featureId, Long actionId,
                                        ActionRequestDTO request) {
        return onWritable(campaignId, userId, speciesId, HttpStatus.OK, () -> null,
                species -> featureTree.editAction(species, featureId, actionId, request));
    }

    @Transactional
    public ResponseEntity<?> removeAction(Long campaignId, Long userId, Long speciesId, Long featureId, Long actionId) {
        return onWritable(campaignId, userId, speciesId, HttpStatus.OK, () -> null,
                species -> featureTree.removeAction(species, featureId, actionId));
    }

    @Transactional
    public ResponseEntity<?> addPassive(Long campaignId, Long userId, Long speciesId, Long featureId,
                                        PassiveRequestDTO request) {
        return onWritable(campaignId, userId, speciesId, HttpStatus.CREATED,
                () -> validatePassive(request),
                species -> featureTree.addPassive(species, featureId, request));
    }

    @Transactional
    public ResponseEntity<?> editPassive(Long campaignId, Long userId, Long speciesId, Long featureId, Long passiveId,
                                         PassiveRequestDTO request) {
        return onWritable(campaignId, userId, speciesId, HttpStatus.OK,
                () -> validatePassive(request),
                species -> featureTree.editPassive(species, featureId, passiveId, request));
    }

    @Transactional
    public ResponseEntity<?> removePassive(Long campaignId, Long userId, Long speciesId, Long featureId, Long passiveId) {
        return onWritable(campaignId, userId, speciesId, HttpStatus.OK, () -> null,
                species -> featureTree.removePassive(species, featureId, passiveId));
    }

    @Transactional
    public ResponseEntity<?> addEffect(Long campaignId, Long userId, Long speciesId, Long featureId, Long passiveId,
                                       EffectRequestDTO request) {
        return onWritable(campaignId, userId, speciesId, HttpStatus.CREATED, () -> null,
                species -> featureTree.addEffect(species, featureId, passiveId, request));
    }

    @Transactional
    public ResponseEntity<?> editEffect(Long campaignId, Long userId, Long speciesId, Long featureId, Long passiveId,
                                        String effectTypeRaw, Long effectId, EffectRequestDTO request) {
        Object effectTypeOrError = actionPassiveRules.resolveEffectType(effectTypeRaw);
        return onWritable(campaignId, userId, speciesId, HttpStatus.OK,
                () -> {
                    if (effectTypeOrError instanceof ResponseEntity<?> error) {
                        return error;
                    }
                    if (request.getEffectType() != effectTypeOrError) {
                        return badRequest("effectType in the URL must match effectType in the request body");
                    }
                    return null;
                },
                species -> featureTree.editEffect(species, featureId, passiveId, (EffectType) effectTypeOrError,
                        effectId, request));
    }

    @Transactional
    public ResponseEntity<?> removeEffect(Long campaignId, Long userId, Long speciesId, Long featureId, Long passiveId,
                                          String effectTypeRaw, Long effectId) {
        Object effectTypeOrError = actionPassiveRules.resolveEffectType(effectTypeRaw);
        return onWritable(campaignId, userId, speciesId, HttpStatus.OK,
                () -> effectTypeOrError instanceof ResponseEntity<?> error ? error : null,
                species -> featureTree.removeEffect(species, featureId, passiveId, (EffectType) effectTypeOrError,
                        effectId));
    }

    private ResponseEntity<?> validatePassive(PassiveRequestDTO request) {
        if (Boolean.TRUE.equals(request.getRequiresAttunement())) {
            return badRequest("requiresAttunement is only allowed on item passives");
        }
        return actionPassiveRules.validatePassiveRequest(request);
    }

    private ResponseEntity<?> onWritable(Long campaignId, Long userId, Long speciesId, HttpStatus success,
                                         Supplier<ResponseEntity<?>> preLookupValidation,
                                         Function<Species, ResponseEntity<?>> operation) {
        ResponseEntity<?> authError = dmOnly(campaignId, userId);
        if (authError != null) {
            return authError;
        }
        ResponseEntity<?> validation = preLookupValidation.get();
        if (validation != null) {
            return validation;
        }
        Optional<Species> found = catalog.findWritable(campaignId, speciesId);
        if (found.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Species species = found.get();
        ResponseEntity<?> error = operation.apply(species);
        if (error != null) {
            return error;
        }
        return ResponseEntity.status(success).body(toDto(species, campaignId));
    }

    // D2-D4 for a would-be parent that the campaign can see.
    private ResponseEntity<?> parentProblem(Species parent) {
        if (parent.getParent() != null) {
            return badRequest("a subspecies can't have subspecies");
        }
        if (!SpeciesCatalog.isLeaf(parent)) {
            return null;
        }
        // Turning a leaf into a parent.
        if (parent.isGlobal()) {
            return badRequest(parent.getName()
                    + " is an SRD species without subspecies; it can't get homebrew subspecies");
        }
        if (parent.getFeatures() != null && !parent.getFeatures().isEmpty()) {
            return conflict(parent.getName() + " has features; a parent species owns none."
                    + " Delete its features before adding a subspecies");
        }
        if (characterRepository.countByLinkedSpecies_Id(parent.getId()) > 0) {
            return conflict("characters are linked to " + parent.getName()
                    + "; link them to another species before adding a subspecies");
        }
        return null;
    }

    // A6: the request's list when given (an explicit [] is kept), else a copy
    // of the parent's, else empty.
    private static <T> Set<T> requestedOrInherited(List<T> requested, Set<T> inherited) {
        if (requested != null) {
            return new HashSet<>(requested);
        }
        return inherited == null ? new HashSet<>() : new HashSet<>(inherited);
    }

    private ResponseEntity<?> validateName(SpeciesRequestDTO request) {
        if (request == null || request.getName() == null || request.getName().isBlank()) {
            return badRequest("name is required");
        }
        if (request.getName().trim().length() > 120) {
            return badRequest("name must be at most 120 characters");
        }
        return null;
    }

    SpeciesDTO toDto(Species species, Long campaignId) {
        List<SpeciesDTO> subspecies = species.getSubspecies() == null ? List.of() : species.getSubspecies().stream()
                .filter(s -> s.isGlobal() || campaignId.equals(s.getCampaignId()))
                .map(s -> toDto(s, campaignId))
                .toList();
        List<FeatureDTO> features = species.getFeatures() == null ? List.of() : species.getFeatures().stream()
                .map(FeatureDtoMapper::toDto)
                .toList();
        return new SpeciesDTO(species.getId(), species.getCampaignId(),
                species.getParent() == null ? null : species.getParent().getId(),
                species.getName(), species.getDescription(),
                species.getSizes().stream().sorted().toList(), species.getCreatureType(),
                species.getSpellcastingAbilities().stream().sorted().toList(),
                SpeciesCatalog.isLeaf(species), features, subspecies);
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

    private ResponseEntity<?> badRequest(String message) {
        return ResponseEntity.badRequest().body(Map.of("message", message));
    }

    private ResponseEntity<?> conflict(String message) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", message));
    }
}
