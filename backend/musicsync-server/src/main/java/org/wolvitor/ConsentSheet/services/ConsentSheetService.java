package org.wolvitor.ConsentSheet.services;

import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.wolvitor.ConsentSheet.entities.ConsentItem;
import org.wolvitor.ConsentSheet.entities.ConsentSelection;
import org.wolvitor.ConsentSheet.repos.ConsentItemRepository;
import org.wolvitor.ConsentSheet.repos.ConsentSelectionRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.utils.CampaignAuthUtils;
import org.wolvitor.dtos.ConsentSheet.ConsentColorCountsDTO;
import org.wolvitor.dtos.ConsentSheet.ConsentSelectionRequestDTO;
import org.wolvitor.dtos.ConsentSheet.ConsentSheetEntryDTO;
import org.wolvitor.dtos.ConsentSheet.ConsentTopicSummaryDTO;
import org.wolvitor.dtos.ConsentSheet.UpsertConsentSheetRequestDTO;
import org.wolvitor.enums.ConsentColor;

import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ConsentSheetService {

    private final ConsentSelectionRepository consentSelectionRepository;
    private final CampaignRepository campaignRepository;
    private final ConsentItemRepository consentItemRepository;
    private final ConsentItemService consentItemService;

    public ResponseEntity<?> getSheet(Long campaignId, Long playerUserId) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        consentItemService.ensureProvisioned(campaignId);
        return ResponseEntity.ok(buildSheet(campaignId, playerUserId));
    }

    public ResponseEntity<?> upsertSheet(Long campaignId, Long playerUserId, UpsertConsentSheetRequestDTO request) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        List<ConsentSelectionRequestDTO> selections = request.getSelections();
        if (selections == null || selections.isEmpty()) {
            return badRequest("selections is required");
        }
        for (ConsentSelectionRequestDTO selection : selections) {
            if (selection.getTopicId() == null) {
                return badRequest("topicId is required for every selection");
            }
            if (selection.getColor() == null) {
                return badRequest("color is required for every selection");
            }
        }
        List<Long> itemIds = selections.stream().map(ConsentSelectionRequestDTO::getTopicId).toList();
        if (new HashSet<>(itemIds).size() != itemIds.size()) {
            return badRequest("duplicate topicId in selections");
        }

        consentItemService.ensureProvisioned(campaignId);

        // Resolving through findByIdAndCampaignId is what stops a player
        // writing an answer against another campaign's item.
        Map<Long, ConsentItem> itemsById = new HashMap<>();
        for (Long itemId : itemIds) {
            Optional<ConsentItem> itemOptional = consentItemRepository.findByIdAndCampaignId(itemId, campaignId);
            if (itemOptional.isEmpty()) {
                return ResponseEntity.notFound().build();
            }
            itemsById.put(itemId, itemOptional.get());
        }

        Instant now = Instant.now();
        for (ConsentSelectionRequestDTO selectionRequest : selections) {
            ConsentSelection selection = consentSelectionRepository
                    .findByCampaignIdAndPlayerUserIdAndItemId(campaignId, playerUserId, selectionRequest.getTopicId())
                    .orElseGet(ConsentSelection::new);
            selection.setCampaignId(campaignId);
            selection.setPlayerUserId(playerUserId);
            selection.setItem(itemsById.get(selectionRequest.getTopicId()));
            selection.setColor(selectionRequest.getColor());
            selection.setUpdatedAt(now);
            // This method is deliberately NOT @Transactional, so each save()
            // below commits on its own - unlike BrewService's documented case,
            // catching the race here does NOT get undone by an outer
            // rollback-only marking. A concurrent double-submit for the same
            // (campaign, player, item) surfaces as a clean 409 instead of an
            // uncaught 500.
            try {
                consentSelectionRepository.save(selection);
            } catch (DataIntegrityViolationException e) {
                return ResponseEntity.status(HttpStatus.CONFLICT)
                        .body(Map.of("message", "concurrent save for the same topic, please retry"));
            }
        }

        return ResponseEntity.ok(buildSheet(campaignId, playerUserId));
    }

    public ResponseEntity<?> getSummary(Long campaignId, Long requesterUserId) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isDungeonMaster(campaignOptional.get(), requesterUserId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "only the campaign's DM can view the consent summary"));
        }

        consentItemService.ensureProvisioned(campaignId);

        Map<Long, List<ConsentSelection>> selectionsByItemId = new HashMap<>();
        for (ConsentSelection selection : consentSelectionRepository.findByCampaignId(campaignId)) {
            // Legacy row: written before this campaign was provisioned and not
            // re-pointed (its topic was inactive, so it has no copy). It has no
            // item to aggregate under, so it is not part of any summary.
            if (selection.getItem() == null) {
                continue;
            }
            selectionsByItemId.computeIfAbsent(selection.getItem().getId(), id -> new java.util.ArrayList<>()).add(selection);
        }

        List<ConsentTopicSummaryDTO> summary = selectionsByItemId.values().stream()
                .map(this::toSummaryDto)
                .filter(dto -> dto.getWorst() != ConsentColor.GREEN)
                .sorted(Comparator.comparing(ConsentTopicSummaryDTO::getTopicId))
                .toList();
        return ResponseEntity.ok(summary);
    }

    private List<ConsentSheetEntryDTO> buildSheet(Long campaignId, Long playerUserId) {
        Map<Long, ConsentColor> colorByItemId = new HashMap<>();
        for (ConsentSelection selection : consentSelectionRepository.findByCampaignIdAndPlayerUserId(campaignId, playerUserId)) {
            if (selection.getItem() != null) {
                colorByItemId.put(selection.getItem().getId(), selection.getColor());
            }
        }

        return consentItemRepository.findByCampaignIdOrderByOrderingAsc(campaignId).stream()
                .map(item -> new ConsentSheetEntryDTO(
                        item.getId(), item.getName(), item.getDescription(), colorByItemId.get(item.getId())))
                .toList();
    }

    private ConsentTopicSummaryDTO toSummaryDto(List<ConsentSelection> selections) {
        ConsentItem item = selections.get(0).getItem();
        int green = 0, yellow = 0, red = 0;
        ConsentColor worst = ConsentColor.GREEN;
        for (ConsentSelection selection : selections) {
            ConsentColor color = selection.getColor();
            switch (color) {
                case GREEN -> green++;
                case YELLOW -> yellow++;
                case RED -> red++;
            }
            if (color.ordinal() > worst.ordinal()) {
                worst = color;
            }
        }
        return new ConsentTopicSummaryDTO(item.getId(), item.getName(), worst, new ConsentColorCountsDTO(green, yellow, red));
    }

    private ResponseEntity<?> badRequest(String message) {
        return ResponseEntity.badRequest().body(Map.of("message", message));
    }
}
