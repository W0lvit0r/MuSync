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
import org.wolvitor.dtos.Classes.FeatureDTO;
import org.wolvitor.dtos.Species.SpeciesDTO;
import org.wolvitor.dtos.Species.SpeciesRequestDTO;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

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
