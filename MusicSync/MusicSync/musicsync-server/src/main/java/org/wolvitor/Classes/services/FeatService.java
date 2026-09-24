package org.wolvitor.Classes.services;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.wolvitor.CharacterSheet.repos.CharacterFeatRepository;
import org.wolvitor.Classes.entities.Feat;
import org.wolvitor.Classes.entities.FeatPrerequisite;
import org.wolvitor.Classes.repos.FeatPrerequisiteRepository;
import org.wolvitor.Classes.repos.FeatRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.utils.CampaignAuthUtils;
import org.wolvitor.dtos.Classes.FeatureDTO;
import org.wolvitor.dtos.Feats.FeatDTO;
import org.wolvitor.dtos.Feats.FeatPrerequisiteDTO;
import org.wolvitor.dtos.Feats.FeatPrerequisiteRequestDTO;
import org.wolvitor.dtos.Feats.FeatRequestDTO;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// The DM feat routes (feats D1-D3, D9, D20, D22; A7, A10), built on
// FeatCatalog's visibility and name rules. Every route is DM-only.
@Service
@RequiredArgsConstructor
public class FeatService {

    private final CampaignRepository campaignRepository;
    private final FeatRepository featRepository;
    private final FeatPrerequisiteRepository featPrerequisiteRepository;
    private final CharacterFeatRepository characterFeatRepository;
    private final FeatCatalog catalog;
    private final FeatureTreeOperations featureTree;
    private final ActionPassiveRules actionPassiveRules;

    public ResponseEntity<?> listFeats(Long campaignId, Long userId) {
        ResponseEntity<?> authError = dmOnly(campaignId, userId);
        if (authError != null) {
            return authError;
        }
        return ResponseEntity.ok(catalog.visible(campaignId).stream().map(this::toDto).toList());
    }

    public ResponseEntity<?> getFeat(Long campaignId, Long userId, Long featId) {
        ResponseEntity<?> authError = dmOnly(campaignId, userId);
        if (authError != null) {
            return authError;
        }
        Optional<Feat> found = catalog.findVisible(campaignId, featId);
        if (found.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(toDto(found.get()));
    }

    @Transactional
    public ResponseEntity<?> createFeat(Long campaignId, Long userId, FeatRequestDTO request) {
        ResponseEntity<?> authError = dmOnly(campaignId, userId);
        if (authError != null) {
            return authError;
        }
        ResponseEntity<?> nameError = validateName(request);
        if (nameError != null) {
            return nameError;
        }
        List<FeatPrerequisiteRequestDTO> prerequisites =
                request.getPrerequisites() == null ? List.of() : request.getPrerequisites();
        ResponseEntity<?> prerequisiteError = prerequisitesProblem(campaignId, null, prerequisites);
        if (prerequisiteError != null) {
            return prerequisiteError;
        }
        Optional<ResponseEntity<?>> nameClash = catalog.nameProblem(campaignId, request.getName(), null);
        if (nameClash.isPresent()) {
            return nameClash.get();
        }

        Feat feat = new Feat(null, campaignId, request.getName().trim());
        feat.setDescription(request.getDescription());
        feat.setRepeatable(Boolean.TRUE.equals(request.getRepeatable()));
        feat.getPrerequisites().addAll(buildPrerequisites(feat, campaignId, prerequisites));
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(featRepository.save(feat)));
    }

    @Transactional
    public ResponseEntity<?> updateFeat(Long campaignId, Long userId, Long featId, FeatRequestDTO request) {
        ResponseEntity<?> authError = dmOnly(campaignId, userId);
        if (authError != null) {
            return authError;
        }
        ResponseEntity<?> nameError = validateName(request);
        if (nameError != null) {
            return nameError;
        }
        // D22, A7: a full replace; a missing list or flag would silently wipe it.
        if (request.getPrerequisites() == null || request.getRepeatable() == null) {
            return badRequest("prerequisites and repeatable are required; send [] for no prerequisites");
        }
        Optional<Feat> found = catalog.findWritable(campaignId, featId);
        if (found.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        ResponseEntity<?> prerequisiteError = prerequisitesProblem(campaignId, featId, request.getPrerequisites());
        if (prerequisiteError != null) {
            return prerequisiteError;
        }
        Optional<ResponseEntity<?>> nameClash = catalog.nameProblem(campaignId, request.getName(), featId);
        if (nameClash.isPresent()) {
            return nameClash.get();
        }

        Feat feat = found.get();
        // D20: a character may hold a repeatable feat more than once.
        if (feat.isRepeatable() && !request.getRepeatable()) {
            int holders = characterFeatRepository.findCharacterIdsHoldingFeatMoreThanOnce(featId).size();
            if (holders > 0) {
                return conflict(holders + (holders == 1 ? " character has " : " characters have ")
                        + feat.getName() + " more than once; it must stay repeatable");
            }
        }
        feat.setName(request.getName().trim());
        feat.setDescription(request.getDescription());
        feat.setRepeatable(request.getRepeatable());
        feat.getPrerequisites().clear();
        feat.getPrerequisites().addAll(buildPrerequisites(feat, campaignId, request.getPrerequisites()));
        return ResponseEntity.ok(toDto(featRepository.save(feat)));
    }

    @Transactional
    public ResponseEntity<?> deleteFeat(Long campaignId, Long userId, Long featId) {
        ResponseEntity<?> authError = dmOnly(campaignId, userId);
        if (authError != null) {
            return authError;
        }
        Optional<Feat> found = catalog.findWritable(campaignId, featId);
        if (found.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Feat feat = found.get();
        // D20.
        long rows = characterFeatRepository.countByFeat_Id(featId);
        if (rows > 0) {
            return conflict(feat.getName() + " is linked to " + rows
                    + (rows == 1 ? " character feat row" : " character feat rows") + "; unlink it first");
        }
        List<FeatPrerequisite> dependents = featPrerequisiteRepository.findByRequiredFeat_Id(featId);
        if (!dependents.isEmpty()) {
            return conflict(feat.getName() + " is a prerequisite of '" + dependents.get(0).getFeat().getName()
                    + "'; remove that prerequisite first");
        }
        featRepository.delete(feat);
        return ResponseEntity.ok().build();
    }

    // --- prerequisites (D9) ---

    private ResponseEntity<?> prerequisitesProblem(Long campaignId, Long ownId,
                                                   List<FeatPrerequisiteRequestDTO> prerequisites) {
        for (FeatPrerequisiteRequestDTO prerequisite : prerequisites) {
            ResponseEntity<?> problem = prerequisiteProblem(campaignId, ownId, prerequisite);
            if (problem != null) {
                return problem;
            }
        }
        return null;
    }

    private ResponseEntity<?> prerequisiteProblem(Long campaignId, Long ownId, FeatPrerequisiteRequestDTO p) {
        if (p == null || p.getType() == null) {
            return badRequest("every prerequisite needs a type");
        }
        return switch (p.getType()) {
            case MIN_LEVEL -> p.getValue() == null || p.getValue() < 1 || p.getValue() > 20
                    ? badRequest("a MIN_LEVEL prerequisite needs a value between 1 and 20") : null;
            case MIN_ABILITY -> p.getValue() == null || p.getValue() < 1 || p.getValue() > 30
                    || p.getAbilities() == null || p.getAbilities().isEmpty()
                    ? badRequest("a MIN_ABILITY prerequisite needs a value between 1 and 30 and at least one ability")
                    : null;
            case SPELLCASTING -> null;
            case PROFICIENCY -> proficiencyProblem(p);
            case FEAT -> requiredFeatProblem(campaignId, ownId, p.getRequiredFeatId());
            case TEXT -> textProblem(p.getText());
        };
    }

    private ResponseEntity<?> proficiencyProblem(FeatPrerequisiteRequestDTO p) {
        if (p.getProficiencyCategory() == null || p.getProficiencyValue() == null) {
            return badRequest("a PROFICIENCY prerequisite needs a proficiencyCategory and a proficiencyValue");
        }
        if (!FeatPrerequisites.isProficiency(p.getProficiencyCategory(), p.getProficiencyValue())) {
            return badRequest("'" + p.getProficiencyValue() + "' is not a " + p.getProficiencyCategory()
                    + " proficiency");
        }
        return null;
    }

    // D9: a global feat, or a feat of the same campaign, and never the feat itself.
    private ResponseEntity<?> requiredFeatProblem(Long campaignId, Long ownId, Long requiredFeatId) {
        if (requiredFeatId == null) {
            return badRequest("a FEAT prerequisite needs a requiredFeatId");
        }
        if (requiredFeatId.equals(ownId)) {
            return badRequest("a feat can't require itself");
        }
        if (catalog.findVisible(campaignId, requiredFeatId).isEmpty()) {
            return badRequest("requiredFeatId must be a global feat or a feat of this campaign");
        }
        return null;
    }

    private ResponseEntity<?> textProblem(String text) {
        if (text == null || text.isBlank()) {
            return badRequest("a TEXT prerequisite needs text");
        }
        if (text.trim().length() > 500) {
            return badRequest("prerequisite text must be at most 500 characters");
        }
        return null;
    }

    // The requests passed prerequisitesProblem; only the type's own fields are kept.
    private List<FeatPrerequisite> buildPrerequisites(Feat feat, Long campaignId,
                                                      List<FeatPrerequisiteRequestDTO> requests) {
        List<FeatPrerequisite> rows = new ArrayList<>();
        for (int i = 0; i < requests.size(); i++) {
            FeatPrerequisiteRequestDTO request = requests.get(i);
            FeatPrerequisite row = new FeatPrerequisite(null, feat, i, request.getType());
            switch (request.getType()) {
                case MIN_LEVEL -> row.setValue(request.getValue());
                case MIN_ABILITY -> {
                    row.setValue(request.getValue());
                    row.getAbilities().addAll(request.getAbilities());
                }
                case PROFICIENCY -> {
                    row.setProficiencyCategory(request.getProficiencyCategory());
                    row.setProficiencyValue(request.getProficiencyValue());
                }
                case FEAT -> row.setRequiredFeat(catalog.findVisible(campaignId, request.getRequiredFeatId())
                        .orElseThrow());
                case TEXT -> row.setText(request.getText().trim());
                case SPELLCASTING -> {
                }
            }
            rows.add(row);
        }
        return rows;
    }

    // --- mapping and helpers ---

    private ResponseEntity<?> validateName(FeatRequestDTO request) {
        if (request == null || request.getName() == null || request.getName().isBlank()) {
            return badRequest("name is required");
        }
        if (request.getName().trim().length() > 120) {
            return badRequest("name must be at most 120 characters");
        }
        return null;
    }

    FeatDTO toDto(Feat feat) {
        List<FeatPrerequisiteDTO> prerequisites = feat.getPrerequisites().stream()
                .map(FeatService::prerequisiteDto)
                .toList();
        List<FeatureDTO> features = feat.getFeatures().stream()
                .map(FeatureDtoMapper::toDto)
                .toList();
        return new FeatDTO(feat.getId(), feat.getCampaignId(), feat.isGlobal(), feat.getName(),
                feat.getDescription(), feat.isRepeatable(), prerequisites, features);
    }

    private static FeatPrerequisiteDTO prerequisiteDto(FeatPrerequisite p) {
        Feat required = p.getRequiredFeat();
        return new FeatPrerequisiteDTO(p.getId(), p.getType(), p.getValue(),
                p.getAbilities().stream().sorted().toList(), p.getProficiencyCategory(), p.getProficiencyValue(),
                required == null ? null : required.getId(), required == null ? null : required.getName(),
                p.getText());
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
