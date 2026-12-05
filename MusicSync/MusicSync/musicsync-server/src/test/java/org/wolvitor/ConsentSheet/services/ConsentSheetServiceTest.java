package org.wolvitor.ConsentSheet.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.ConsentSheet.entities.ConsentItem;
import org.wolvitor.ConsentSheet.entities.ConsentSelection;
import org.wolvitor.ConsentSheet.entities.Topic;
import org.wolvitor.ConsentSheet.repos.ConsentItemRepository;
import org.wolvitor.ConsentSheet.repos.ConsentSelectionRepository;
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
    private ConsentSelectionRepository consentSelectionRepository;

    @Mock
    private CampaignRepository campaignRepository;

    @Mock
    private ConsentItemRepository consentItemRepository;

    @Mock
    private ConsentItemService consentItemService;

    private ConsentSheetService consentSheetService;

    private Campaign campaignWithOwner(long ownerId) {
        User owner = new User(ownerId, "DM", "dm@example.invalid", null, null, true, null, null);
        return new Campaign(1L, "Test Campaign", "code", Collections.singletonList(owner), owner, Collections.emptyList(), null);
    }

    private ConsentItem item(long id, String name, int ordering) {
        return new ConsentItem(id, 1L, name, "desc for " + name, ordering, null);
    }

    // Only needed by the legacy-row test: a selection still pointing at a
    // global Topic because its campaign has not been provisioned yet.
    private Topic topic(long id, String name, int ordering) {
        return new Topic(id, name, "desc for " + name, ordering, true);
    }

    // ExtendWith(MockitoExtension) doesn't wire constructors, so build the
    // service by hand rather than via @InjectMocks - keeps the field order
    // irrelevant to the test.
    private ConsentSheetService service() {
        return new ConsentSheetService(consentSelectionRepository, campaignRepository,
                consentItemRepository, consentItemService);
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
    void getSheetProvisionsTheCampaignBeforeReadingIt() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(consentItemRepository.findByCampaignIdOrderByOrderingAsc(1L)).thenReturn(List.of());
        when(consentSelectionRepository.findByCampaignIdAndPlayerUserId(1L, 5L)).thenReturn(List.of());
        consentSheetService = service();

        consentSheetService.getSheet(1L, 5L);

        verify(consentItemService).ensureProvisioned(1L);
    }

    @Test
    void getSheetReturnsOneEntryPerCampaignItemInOrderWithNullColorWhenNothingSaved() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(consentItemRepository.findByCampaignIdOrderByOrderingAsc(1L))
                .thenReturn(List.of(item(10L, "Blood", 1), item(11L, "Clowns", 2)));
        when(consentSelectionRepository.findByCampaignIdAndPlayerUserId(1L, 5L)).thenReturn(List.of());
        consentSheetService = service();

        ResponseEntity<?> response = consentSheetService.getSheet(1L, 5L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        @SuppressWarnings("unchecked")
        List<ConsentSheetEntryDTO> body = (List<ConsentSheetEntryDTO>) response.getBody();
        assertThat(body).extracting(ConsentSheetEntryDTO::getTopicId, ConsentSheetEntryDTO::getTopicName)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(10L, "Blood"),
                        org.assertj.core.groups.Tuple.tuple(11L, "Clowns"));
        assertThat(body.get(0).getColor()).isNull();
    }

    @Test
    void getSheetMergesInExistingSelections() {
        ConsentItem blood = item(10L, "Blood", 1);
        ConsentItem clowns = item(11L, "Clowns", 2);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(consentItemRepository.findByCampaignIdOrderByOrderingAsc(1L)).thenReturn(List.of(blood, clowns));
        when(consentSelectionRepository.findByCampaignIdAndPlayerUserId(1L, 5L))
                .thenReturn(List.of(new ConsentSelection(10L, 1L, 5L, null, clowns, ConsentColor.RED, Instant.now())));
        consentSheetService = service();

        ResponseEntity<?> response = consentSheetService.getSheet(1L, 5L);

        @SuppressWarnings("unchecked")
        List<ConsentSheetEntryDTO> body = (List<ConsentSheetEntryDTO>) response.getBody();
        assertThat(body.get(0).getColor()).isNull();
        assertThat(body.get(1).getColor()).isEqualTo(ConsentColor.RED);
    }

    @Test
    void getSheetIgnoresLegacySelectionsThatHaveNotBeenRePointedYet() {
        ConsentItem blood = item(10L, "Blood", 1);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(consentItemRepository.findByCampaignIdOrderByOrderingAsc(1L)).thenReturn(List.of(blood));
        when(consentSelectionRepository.findByCampaignIdAndPlayerUserId(1L, 5L))
                .thenReturn(List.of(new ConsentSelection(10L, 1L, 5L, topic(1L, "Legacy", 1), null, ConsentColor.RED, Instant.now())));
        consentSheetService = service();

        ResponseEntity<?> response = consentSheetService.getSheet(1L, 5L);

        @SuppressWarnings("unchecked")
        List<ConsentSheetEntryDTO> body = (List<ConsentSheetEntryDTO>) response.getBody();
        assertThat(body.get(0).getColor()).isNull();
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
    void upsertSheetRejectsAnItemFromAnotherCampaignWith404() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(consentItemRepository.findByIdAndCampaignId(999L, 1L)).thenReturn(Optional.empty());
        consentSheetService = service();

        ResponseEntity<?> response = consentSheetService.upsertSheet(1L, 5L,
                new UpsertConsentSheetRequestDTO(List.of(new ConsentSelectionRequestDTO(999L, ConsentColor.RED))));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        verify(consentSelectionRepository, never()).save(any());
    }

    @Test
    void upsertSheetCreatesNewSelectionAndReturnsRefreshedSheet() {
        ConsentItem blood = item(10L, "Blood", 1);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(consentItemRepository.findByIdAndCampaignId(10L, 1L)).thenReturn(Optional.of(blood));
        when(consentSelectionRepository.findByCampaignIdAndPlayerUserIdAndItemId(1L, 5L, 10L)).thenReturn(Optional.empty());
        // getSheet() is called internally afterwards to build the response
        when(consentItemRepository.findByCampaignIdOrderByOrderingAsc(1L)).thenReturn(List.of(blood));
        when(consentSelectionRepository.findByCampaignIdAndPlayerUserId(1L, 5L))
                .thenReturn(List.of(new ConsentSelection(10L, 1L, 5L, null, blood, ConsentColor.YELLOW, Instant.now())));
        consentSheetService = service();

        ResponseEntity<?> response = consentSheetService.upsertSheet(1L, 5L,
                new UpsertConsentSheetRequestDTO(List.of(new ConsentSelectionRequestDTO(10L, ConsentColor.YELLOW))));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        ArgumentCaptor<ConsentSelection> savedCaptor = ArgumentCaptor.forClass(ConsentSelection.class);
        verify(consentSelectionRepository).save(savedCaptor.capture());
        ConsentSelection saved = savedCaptor.getValue();
        assertThat(saved.getCampaignId()).isEqualTo(1L);
        assertThat(saved.getPlayerUserId()).isEqualTo(5L);
        assertThat(saved.getColor()).isEqualTo(ConsentColor.YELLOW);
        assertThat(saved.getItem()).isSameAs(blood);
        assertThat(saved.getTopic()).isNull();
        @SuppressWarnings("unchecked")
        List<ConsentSheetEntryDTO> body = (List<ConsentSheetEntryDTO>) response.getBody();
        assertThat(body.get(0).getColor()).isEqualTo(ConsentColor.YELLOW);
    }

    @Test
    void upsertSheetConcurrentRaceOnUniqueConstraintReturnsConflict() {
        ConsentItem blood = item(10L, "Blood", 1);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(consentItemRepository.findByIdAndCampaignId(10L, 1L)).thenReturn(Optional.of(blood));
        when(consentSelectionRepository.findByCampaignIdAndPlayerUserIdAndItemId(1L, 5L, 10L)).thenReturn(Optional.empty());
        when(consentSelectionRepository.save(any(ConsentSelection.class)))
                .thenThrow(new org.springframework.dao.DataIntegrityViolationException("duplicate"));
        consentSheetService = service();

        ResponseEntity<?> response = consentSheetService.upsertSheet(1L, 5L,
                new UpsertConsentSheetRequestDTO(List.of(new ConsentSelectionRequestDTO(10L, ConsentColor.YELLOW))));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void upsertSheetUpdatesExistingSelectionInPlace() {
        ConsentItem blood = item(10L, "Blood", 1);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(consentItemRepository.findByIdAndCampaignId(10L, 1L)).thenReturn(Optional.of(blood));
        ConsentSelection existing = new ConsentSelection(10L, 1L, 5L, null, blood, ConsentColor.GREEN, Instant.parse("2026-01-01T00:00:00Z"));
        when(consentSelectionRepository.findByCampaignIdAndPlayerUserIdAndItemId(1L, 5L, 10L)).thenReturn(Optional.of(existing));
        when(consentItemRepository.findByCampaignIdOrderByOrderingAsc(1L)).thenReturn(List.of(blood));
        when(consentSelectionRepository.findByCampaignIdAndPlayerUserId(1L, 5L)).thenReturn(List.of(existing));
        consentSheetService = service();

        consentSheetService.upsertSheet(1L, 5L,
                new UpsertConsentSheetRequestDTO(List.of(new ConsentSelectionRequestDTO(10L, ConsentColor.RED))));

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
    void getSummaryOmitsAllGreenItems() {
        ConsentItem blood = item(10L, "Blood", 1);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(consentSelectionRepository.findByCampaignId(1L)).thenReturn(List.of(
                new ConsentSelection(1L, 1L, 5L, null, blood, ConsentColor.GREEN, Instant.now()),
                new ConsentSelection(2L, 1L, 6L, null, blood, ConsentColor.GREEN, Instant.now())));
        consentSheetService = service();

        ResponseEntity<?> response = consentSheetService.getSummary(1L, 99L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((List<?>) response.getBody()).isEmpty();
    }

    @Test
    void getSummaryIgnoresLegacySelectionsThatHaveNotBeenRePointedYet() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(consentSelectionRepository.findByCampaignId(1L)).thenReturn(List.of(
                new ConsentSelection(1L, 1L, 5L, topic(1L, "Legacy", 1), null, ConsentColor.RED, Instant.now())));
        consentSheetService = service();

        ResponseEntity<?> response = consentSheetService.getSummary(1L, 99L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((List<?>) response.getBody()).isEmpty();
    }

    @Test
    void getSummaryComputesWorstColorAndCountsForFlaggedItems() {
        ConsentItem blood = item(10L, "Blood", 1);
        ConsentItem sexism = item(11L, "Sexism", 2);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(consentSelectionRepository.findByCampaignId(1L)).thenReturn(List.of(
                new ConsentSelection(1L, 1L, 5L, null, blood, ConsentColor.GREEN, Instant.now()),
                new ConsentSelection(2L, 1L, 6L, null, blood, ConsentColor.GREEN, Instant.now()),
                new ConsentSelection(3L, 1L, 7L, null, blood, ConsentColor.GREEN, Instant.now()),
                new ConsentSelection(4L, 1L, 8L, null, blood, ConsentColor.YELLOW, Instant.now()),
                new ConsentSelection(5L, 1L, 5L, null, sexism, ConsentColor.GREEN, Instant.now()),
                new ConsentSelection(6L, 1L, 6L, null, sexism, ConsentColor.YELLOW, Instant.now()),
                new ConsentSelection(7L, 1L, 7L, null, sexism, ConsentColor.YELLOW, Instant.now()),
                new ConsentSelection(8L, 1L, 8L, null, sexism, ConsentColor.RED, Instant.now())));
        consentSheetService = service();

        ResponseEntity<?> response = consentSheetService.getSummary(1L, 99L);

        @SuppressWarnings("unchecked")
        List<ConsentTopicSummaryDTO> body = (List<ConsentTopicSummaryDTO>) response.getBody();
        assertThat(body).hasSize(2);
        ConsentTopicSummaryDTO bloodSummary = body.stream().filter(d -> d.getTopicId().equals(10L)).findFirst().orElseThrow();
        assertThat(bloodSummary.getWorst()).isEqualTo(ConsentColor.YELLOW);
        assertThat(bloodSummary.getCounts().getGreen()).isEqualTo(3);
        assertThat(bloodSummary.getCounts().getYellow()).isEqualTo(1);
        assertThat(bloodSummary.getCounts().getRed()).isEqualTo(0);
        ConsentTopicSummaryDTO sexismSummary = body.stream().filter(d -> d.getTopicId().equals(11L)).findFirst().orElseThrow();
        assertThat(sexismSummary.getWorst()).isEqualTo(ConsentColor.RED);
        assertThat(sexismSummary.getCounts().getRed()).isEqualTo(1);
    }
}
