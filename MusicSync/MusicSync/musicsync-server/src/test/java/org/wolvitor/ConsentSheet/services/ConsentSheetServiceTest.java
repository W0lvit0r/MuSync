package org.wolvitor.ConsentSheet.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.ConsentSheet.entities.ConsentSelection;
import org.wolvitor.ConsentSheet.entities.Topic;
import org.wolvitor.ConsentSheet.repos.ConsentSelectionRepository;
import org.wolvitor.ConsentSheet.repos.TopicRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.User;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.dtos.ConsentSheet.ConsentSelectionRequestDTO;
import org.wolvitor.dtos.ConsentSheet.ConsentSheetEntryDTO;
import org.wolvitor.dtos.ConsentSheet.ConsentTopicSummaryDTO;
import org.wolvitor.dtos.ConsentSheet.UpsertConsentSheetRequestDTO;
import org.wolvitor.enums.ConsentColor;

import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ConsentSheetServiceTest {

    @Mock
    private TopicRepository topicRepository;

    @Mock
    private ConsentSelectionRepository consentSelectionRepository;

    @Mock
    private CampaignRepository campaignRepository;

    private ConsentSheetService consentSheetService;

    private Campaign campaignWithOwner(long ownerId) {
        User owner = new User(ownerId, "DM", "dm@example.invalid", null, null, true, null);
        return new Campaign(1L, "Test Campaign", "code", Collections.singletonList(owner), owner, Collections.emptyList(), null);
    }

    private Topic topic(long id, String name, int ordering) {
        return new Topic(id, name, "desc for " + name, ordering, true);
    }

    // ExtendWith(MockitoExtension) doesn't wire constructors, so build the
    // service by hand rather than via @InjectMocks - keeps the field order
    // irrelevant to the test.
    private ConsentSheetService service() {
        return new ConsentSheetService(topicRepository, consentSelectionRepository, campaignRepository);
    }

    // --- getSheet ---

    @Test
    void getSheetCampaignNotFoundIs404() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.empty());
        consentSheetService = service();

        ResponseEntity<?> response = consentSheetService.getSheet(1L, 5L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void getSheetReturnsAllActiveTopicsWithNullColorWhenNothingSaved() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        Topic blood = topic(1L, "Blood", 1);
        when(topicRepository.findByActiveTrueOrderByOrderingAsc()).thenReturn(List.of(blood));
        when(consentSelectionRepository.findByCampaignIdAndPlayerUserId(1L, 5L)).thenReturn(List.of());
        consentSheetService = service();

        ResponseEntity<?> response = consentSheetService.getSheet(1L, 5L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        @SuppressWarnings("unchecked")
        List<ConsentSheetEntryDTO> body = (List<ConsentSheetEntryDTO>) response.getBody();
        assertThat(body).hasSize(1);
        assertThat(body.get(0).getTopicId()).isEqualTo(1L);
        assertThat(body.get(0).getColor()).isNull();
    }

    @Test
    void getSheetMergesInExistingSelections() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        Topic blood = topic(1L, "Blood", 1);
        Topic spiders = topic(2L, "Spiders", 2);
        when(topicRepository.findByActiveTrueOrderByOrderingAsc()).thenReturn(List.of(blood, spiders));
        when(consentSelectionRepository.findByCampaignIdAndPlayerUserId(1L, 5L))
                .thenReturn(List.of(new ConsentSelection(10L, 1L, 5L, spiders, null, ConsentColor.RED, Instant.now())));
        consentSheetService = service();

        ResponseEntity<?> response = consentSheetService.getSheet(1L, 5L);

        @SuppressWarnings("unchecked")
        List<ConsentSheetEntryDTO> body = (List<ConsentSheetEntryDTO>) response.getBody();
        assertThat(body.get(0).getColor()).isNull();
        assertThat(body.get(1).getColor()).isEqualTo(ConsentColor.RED);
    }

    // --- upsertSheet ---

    @Test
    void upsertSheetCampaignNotFoundIs404() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.empty());
        consentSheetService = service();

        ResponseEntity<?> response = consentSheetService.upsertSheet(1L, 5L,
                new UpsertConsentSheetRequestDTO(List.of(new ConsentSelectionRequestDTO(1L, ConsentColor.RED))));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void upsertSheetMissingSelectionsIsBadRequest() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        consentSheetService = service();

        ResponseEntity<?> response = consentSheetService.upsertSheet(1L, 5L, new UpsertConsentSheetRequestDTO(List.of()));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void upsertSheetMissingColorIsBadRequest() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        consentSheetService = service();

        ResponseEntity<?> response = consentSheetService.upsertSheet(1L, 5L,
                new UpsertConsentSheetRequestDTO(List.of(new ConsentSelectionRequestDTO(1L, null))));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void upsertSheetDuplicateTopicIdIsBadRequest() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        consentSheetService = service();

        ResponseEntity<?> response = consentSheetService.upsertSheet(1L, 5L, new UpsertConsentSheetRequestDTO(List.of(
                new ConsentSelectionRequestDTO(1L, ConsentColor.RED),
                new ConsentSelectionRequestDTO(1L, ConsentColor.GREEN))));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void upsertSheetUnknownTopicIs404() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(topicRepository.findById(1L)).thenReturn(Optional.empty());
        consentSheetService = service();

        ResponseEntity<?> response = consentSheetService.upsertSheet(1L, 5L,
                new UpsertConsentSheetRequestDTO(List.of(new ConsentSelectionRequestDTO(1L, ConsentColor.RED))));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void upsertSheetCreatesNewSelectionAndReturnsRefreshedSheet() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        Topic blood = topic(1L, "Blood", 1);
        when(topicRepository.findById(1L)).thenReturn(Optional.of(blood));
        when(consentSelectionRepository.findByCampaignIdAndPlayerUserIdAndTopicId(1L, 5L, 1L)).thenReturn(Optional.empty());
        // getSheet() is called internally afterwards to build the response
        when(topicRepository.findByActiveTrueOrderByOrderingAsc()).thenReturn(List.of(blood));
        when(consentSelectionRepository.findByCampaignIdAndPlayerUserId(1L, 5L))
                .thenReturn(List.of(new ConsentSelection(10L, 1L, 5L, blood, null, ConsentColor.YELLOW, Instant.now())));
        consentSheetService = service();

        ResponseEntity<?> response = consentSheetService.upsertSheet(1L, 5L,
                new UpsertConsentSheetRequestDTO(List.of(new ConsentSelectionRequestDTO(1L, ConsentColor.YELLOW))));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        ArgumentCaptor<ConsentSelection> savedCaptor = ArgumentCaptor.forClass(ConsentSelection.class);
        verify(consentSelectionRepository).save(savedCaptor.capture());
        ConsentSelection saved = savedCaptor.getValue();
        assertThat(saved.getCampaignId()).isEqualTo(1L);
        assertThat(saved.getPlayerUserId()).isEqualTo(5L);
        assertThat(saved.getColor()).isEqualTo(ConsentColor.YELLOW);
        assertThat(saved.getTopic()).isSameAs(blood);
        @SuppressWarnings("unchecked")
        List<ConsentSheetEntryDTO> body = (List<ConsentSheetEntryDTO>) response.getBody();
        assertThat(body.get(0).getColor()).isEqualTo(ConsentColor.YELLOW);
    }

    @Test
    void upsertSheetConcurrentRaceOnUniqueConstraintReturnsConflict() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        Topic blood = topic(1L, "Blood", 1);
        when(topicRepository.findById(1L)).thenReturn(Optional.of(blood));
        when(consentSelectionRepository.findByCampaignIdAndPlayerUserIdAndTopicId(1L, 5L, 1L)).thenReturn(Optional.empty());
        when(consentSelectionRepository.save(any(ConsentSelection.class)))
                .thenThrow(new org.springframework.dao.DataIntegrityViolationException("duplicate"));
        consentSheetService = service();

        ResponseEntity<?> response = consentSheetService.upsertSheet(1L, 5L,
                new UpsertConsentSheetRequestDTO(List.of(new ConsentSelectionRequestDTO(1L, ConsentColor.YELLOW))));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void upsertSheetUpdatesExistingSelectionInPlace() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        Topic blood = topic(1L, "Blood", 1);
        when(topicRepository.findById(1L)).thenReturn(Optional.of(blood));
        ConsentSelection existing = new ConsentSelection(10L, 1L, 5L, blood, null, ConsentColor.GREEN, Instant.parse("2026-01-01T00:00:00Z"));
        when(consentSelectionRepository.findByCampaignIdAndPlayerUserIdAndTopicId(1L, 5L, 1L)).thenReturn(Optional.of(existing));
        when(topicRepository.findByActiveTrueOrderByOrderingAsc()).thenReturn(List.of(blood));
        when(consentSelectionRepository.findByCampaignIdAndPlayerUserId(1L, 5L)).thenReturn(List.of(existing));
        consentSheetService = service();

        consentSheetService.upsertSheet(1L, 5L,
                new UpsertConsentSheetRequestDTO(List.of(new ConsentSelectionRequestDTO(1L, ConsentColor.RED))));

        ArgumentCaptor<ConsentSelection> savedCaptor = ArgumentCaptor.forClass(ConsentSelection.class);
        verify(consentSelectionRepository).save(savedCaptor.capture());
        assertThat(savedCaptor.getValue().getId()).isEqualTo(10L);
        assertThat(savedCaptor.getValue().getColor()).isEqualTo(ConsentColor.RED);
    }

    // --- getSummary ---

    @Test
    void getSummaryCampaignNotFoundIs404() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.empty());
        consentSheetService = service();

        ResponseEntity<?> response = consentSheetService.getSummary(1L, 99L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void getSummaryByNonDmIsForbidden() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        consentSheetService = service();

        ResponseEntity<?> response = consentSheetService.getSummary(1L, 5L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void getSummaryOmitsAllGreenTopics() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        Topic blood = topic(1L, "Blood", 1);
        when(consentSelectionRepository.findByCampaignId(1L)).thenReturn(List.of(
                new ConsentSelection(1L, 1L, 5L, blood, null, ConsentColor.GREEN, Instant.now()),
                new ConsentSelection(2L, 1L, 6L, blood, null, ConsentColor.GREEN, Instant.now())));
        consentSheetService = service();

        ResponseEntity<?> response = consentSheetService.getSummary(1L, 99L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((List<?>) response.getBody()).isEmpty();
    }

    @Test
    void getSummaryComputesWorstColorAndCountsForFlaggedTopics() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        Topic blood = topic(1L, "Blood", 1);
        Topic sexism = topic(2L, "Sexism", 2);
        when(consentSelectionRepository.findByCampaignId(1L)).thenReturn(List.of(
                new ConsentSelection(1L, 1L, 5L, blood, null, ConsentColor.GREEN, Instant.now()),
                new ConsentSelection(2L, 1L, 6L, blood, null, ConsentColor.GREEN, Instant.now()),
                new ConsentSelection(3L, 1L, 7L, blood, null, ConsentColor.GREEN, Instant.now()),
                new ConsentSelection(4L, 1L, 8L, blood, null, ConsentColor.YELLOW, Instant.now()),
                new ConsentSelection(5L, 1L, 5L, sexism, null, ConsentColor.GREEN, Instant.now()),
                new ConsentSelection(6L, 1L, 6L, sexism, null, ConsentColor.YELLOW, Instant.now()),
                new ConsentSelection(7L, 1L, 7L, sexism, null, ConsentColor.YELLOW, Instant.now()),
                new ConsentSelection(8L, 1L, 8L, sexism, null, ConsentColor.RED, Instant.now())));
        consentSheetService = service();

        ResponseEntity<?> response = consentSheetService.getSummary(1L, 99L);

        @SuppressWarnings("unchecked")
        List<ConsentTopicSummaryDTO> body = (List<ConsentTopicSummaryDTO>) response.getBody();
        assertThat(body).hasSize(2);
        ConsentTopicSummaryDTO bloodSummary = body.stream().filter(d -> d.getTopicId().equals(1L)).findFirst().orElseThrow();
        assertThat(bloodSummary.getWorst()).isEqualTo(ConsentColor.YELLOW);
        assertThat(bloodSummary.getCounts().getGreen()).isEqualTo(3);
        assertThat(bloodSummary.getCounts().getYellow()).isEqualTo(1);
        assertThat(bloodSummary.getCounts().getRed()).isEqualTo(0);
        ConsentTopicSummaryDTO sexismSummary = body.stream().filter(d -> d.getTopicId().equals(2L)).findFirst().orElseThrow();
        assertThat(sexismSummary.getWorst()).isEqualTo(ConsentColor.RED);
        assertThat(sexismSummary.getCounts().getRed()).isEqualTo(1);
    }
}
