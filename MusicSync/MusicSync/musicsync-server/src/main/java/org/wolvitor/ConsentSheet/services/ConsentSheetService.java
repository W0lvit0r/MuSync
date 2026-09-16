package org.wolvitor.ConsentSheet.services;

import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.wolvitor.ConsentSheet.entities.ConsentSelection;
import org.wolvitor.ConsentSheet.entities.Topic;
import org.wolvitor.ConsentSheet.repos.ConsentSelectionRepository;
import org.wolvitor.ConsentSheet.repos.TopicRepository;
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

    private final TopicRepository topicRepository;
    private final ConsentSelectionRepository consentSelectionRepository;
    private final CampaignRepository campaignRepository;

    public ResponseEntity<?> getSheet(Long campaignId, Long playerUserId) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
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
        List<Long> topicIds = selections.stream().map(ConsentSelectionRequestDTO::getTopicId).toList();
        if (new HashSet<>(topicIds).size() != topicIds.size()) {
            return badRequest("duplicate topicId in selections");
        }

        Map<Long, Topic> topicsById = new HashMap<>();
        for (Long topicId : topicIds) {
            Optional<Topic> topicOptional = topicRepository.findById(topicId);
            if (topicOptional.isEmpty()) {
                return ResponseEntity.notFound().build();
            }
            topicsById.put(topicId, topicOptional.get());
        }

        Instant now = Instant.now();
        for (ConsentSelectionRequestDTO selectionRequest : selections) {
            ConsentSelection selection = consentSelectionRepository
                    .findByCampaignIdAndPlayerUserIdAndTopicId(campaignId, playerUserId, selectionRequest.getTopicId())
                    .orElseGet(ConsentSelection::new);
            selection.setCampaignId(campaignId);
            selection.setPlayerUserId(playerUserId);
            selection.setTopic(topicsById.get(selectionRequest.getTopicId()));
            selection.setColor(selectionRequest.getColor());
            selection.setUpdatedAt(now);
            // This method is deliberately NOT @Transactional, so each save() below
            // commits on its own - unlike BrewService's documented case, catching
            // the race here does NOT get undone by an outer rollback-only marking.
            // A concurrent double-submit for the same (campaign, player, topic)
            // surfaces as a clean 409 instead of an uncaught 500.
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

        Map<Long, List<ConsentSelection>> selectionsByTopicId = new HashMap<>();
        for (ConsentSelection selection : consentSelectionRepository.findByCampaignId(campaignId)) {
            selectionsByTopicId.computeIfAbsent(selection.getTopic().getId(), id -> new java.util.ArrayList<>()).add(selection);
        }

        List<ConsentTopicSummaryDTO> summary = selectionsByTopicId.values().stream()
                .map(this::toSummaryDto)
                .filter(dto -> dto.getWorst() != ConsentColor.GREEN)
                .sorted(Comparator.comparing(ConsentTopicSummaryDTO::getTopicId))
                .toList();
        return ResponseEntity.ok(summary);
    }

    private List<ConsentSheetEntryDTO> buildSheet(Long campaignId, Long playerUserId) {
        Map<Long, ConsentColor> colorByTopicId = new HashMap<>();
        for (ConsentSelection selection : consentSelectionRepository.findByCampaignIdAndPlayerUserId(campaignId, playerUserId)) {
            colorByTopicId.put(selection.getTopic().getId(), selection.getColor());
        }

        return topicRepository.findByActiveTrueOrderByOrderingAsc().stream()
                .map(topic -> new ConsentSheetEntryDTO(
                        topic.getId(), topic.getName(), topic.getDescription(), colorByTopicId.get(topic.getId())))
                .toList();
    }

    private ConsentTopicSummaryDTO toSummaryDto(List<ConsentSelection> selections) {
        Topic topic = selections.get(0).getTopic();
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
        return new ConsentTopicSummaryDTO(topic.getId(), topic.getName(), worst, new ConsentColorCountsDTO(green, yellow, red));
    }

    private ResponseEntity<?> badRequest(String message) {
        return ResponseEntity.badRequest().body(Map.of("message", message));
    }
}
