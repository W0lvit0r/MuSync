package org.wolvitor.ConsentSheet.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.ConsentSheet.entities.ConsentItem;
import org.wolvitor.ConsentSheet.repos.ConsentItemRepository;
import org.wolvitor.ConsentSheet.repos.ConsentSelectionRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.User;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.dtos.ConsentSheet.ConsentItemDTO;
import org.wolvitor.dtos.ConsentSheet.ConsentItemRequestDTO;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ConsentItemServiceTest {

    @Mock
    private ConsentItemRepository consentItemRepository;

    @Mock
    private ConsentSelectionRepository consentSelectionRepository;

    @Mock
    private CampaignRepository campaignRepository;

    @Mock
    private ConsentItemProvisioner provisioner;

    private ConsentItemService service() {
        return new ConsentItemService(
                consentItemRepository, consentSelectionRepository, campaignRepository, provisioner);
    }

    private Campaign campaignWithOwner(long ownerId) {
        User owner = new User(ownerId, "DM", "dm@example.invalid", null, null, true, null, null);
        return new Campaign(1L, "Test Campaign", "code", Collections.singletonList(owner), owner,
                Collections.emptyList(), null);
    }

    private ConsentItem item(long id, String name, int ordering) {
        return new ConsentItem(id, 1L, name, "desc", ordering, null);
    }

    // --- ensureProvisioned ---

    @Test
    void provisionsACampaignThatHasNoItemsYet() {
        when(consentItemRepository.existsByCampaignId(7L)).thenReturn(false);

        service().ensureProvisioned(7L);

        verify(provisioner).provision(7L);
    }

    @Test
    void isANoOpForAnAlreadyProvisionedCampaign() {
        when(consentItemRepository.existsByCampaignId(7L)).thenReturn(true);

        service().ensureProvisioned(7L);

        verify(provisioner, never()).provision(7L);
    }

    @Test
    void swallowsTheConstraintViolationWhenAConcurrentCallWonTheRace() {
        when(consentItemRepository.existsByCampaignId(7L)).thenReturn(false);
        doThrow(new DataIntegrityViolationException("duplicate key"))
                .when(provisioner).provision(7L);

        assertThatCode(() -> service().ensureProvisioned(7L)).doesNotThrowAnyException();
    }

    // --- listItems ---

    @Test
    void listReturnsEveryItemIncludingUnansweredOnes() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(9L)));
        when(consentItemRepository.existsByCampaignId(1L)).thenReturn(true);
        when(consentItemRepository.findByCampaignIdOrderByOrderingAsc(1L))
                .thenReturn(List.of(item(10L, "Blood", 1), item(11L, "Clowns", 2)));

        ResponseEntity<?> response = service().listItems(1L, 9L);

        @SuppressWarnings("unchecked")
        List<ConsentItemDTO> body = (List<ConsentItemDTO>) response.getBody();
        assertThat(body).extracting(ConsentItemDTO::getName).containsExactly("Blood", "Clowns");
    }

    @Test
    void listIsForbiddenForANonOwner() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(9L)));

        ResponseEntity<?> response = service().listItems(1L, 5L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void listIs404ForAnUnknownCampaign() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.empty());

        assertThat(service().listItems(1L, 9L).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    // --- createItem ---

    @Test
    void createAppendsAfterTheHighestOrdering() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(9L)));
        when(consentItemRepository.existsByCampaignId(1L)).thenReturn(true);
        when(consentItemRepository.findByCampaignIdAndNameIgnoreCase(1L, "Clowns")).thenReturn(Optional.empty());
        when(consentItemRepository.findFirstByCampaignIdOrderByOrderingDesc(1L))
                .thenReturn(Optional.of(item(10L, "Blood", 4)));
        when(consentItemRepository.save(any(ConsentItem.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ResponseEntity<?> response =
                service().createItem(1L, 9L, new ConsentItemRequestDTO("Clowns", null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        ArgumentCaptor<ConsentItem> saved = ArgumentCaptor.forClass(ConsentItem.class);
        verify(consentItemRepository).save(saved.capture());
        assertThat(saved.getValue().getOrdering()).isEqualTo(5);
        assertThat(saved.getValue().getCampaignId()).isEqualTo(1L);
        assertThat(saved.getValue().getSourceTopicId()).isNull();
    }

    @Test
    void createStartsAtOrderingOneOnAnEmptySheet() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(9L)));
        when(consentItemRepository.existsByCampaignId(1L)).thenReturn(true);
        when(consentItemRepository.findByCampaignIdAndNameIgnoreCase(1L, "Clowns")).thenReturn(Optional.empty());
        when(consentItemRepository.findFirstByCampaignIdOrderByOrderingDesc(1L)).thenReturn(Optional.empty());
        when(consentItemRepository.save(any(ConsentItem.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        service().createItem(1L, 9L, new ConsentItemRequestDTO("Clowns", null));

        ArgumentCaptor<ConsentItem> saved = ArgumentCaptor.forClass(ConsentItem.class);
        verify(consentItemRepository).save(saved.capture());
        assertThat(saved.getValue().getOrdering()).isEqualTo(1);
    }

    @Test
    void createTrimsTheNameAndRejectsABlankOne() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(9L)));
        when(consentItemRepository.existsByCampaignId(1L)).thenReturn(true);

        ResponseEntity<?> response = service().createItem(1L, 9L, new ConsentItemRequestDTO("   ", null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        verify(consentItemRepository, never()).save(any());
    }

    @Test
    void createRejectsANameOver120Characters() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(9L)));
        when(consentItemRepository.existsByCampaignId(1L)).thenReturn(true);

        ResponseEntity<?> response =
                service().createItem(1L, 9L, new ConsentItemRequestDTO("x".repeat(121), null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void createRejectsADuplicateNameIgnoringCaseAndSurroundingSpace() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(9L)));
        when(consentItemRepository.existsByCampaignId(1L)).thenReturn(true);
        when(consentItemRepository.findByCampaignIdAndNameIgnoreCase(1L, "blood"))
                .thenReturn(Optional.of(item(10L, "Blood", 1)));

        ResponseEntity<?> response =
                service().createItem(1L, 9L, new ConsentItemRequestDTO("  blood  ", null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        verify(consentItemRepository, never()).save(any());
    }

    @Test
    void createStoresABlankDescriptionAsNull() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(9L)));
        when(consentItemRepository.existsByCampaignId(1L)).thenReturn(true);
        when(consentItemRepository.findByCampaignIdAndNameIgnoreCase(1L, "Clowns")).thenReturn(Optional.empty());
        when(consentItemRepository.findFirstByCampaignIdOrderByOrderingDesc(1L)).thenReturn(Optional.empty());
        when(consentItemRepository.save(any(ConsentItem.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        service().createItem(1L, 9L, new ConsentItemRequestDTO("Clowns", "   "));

        ArgumentCaptor<ConsentItem> saved = ArgumentCaptor.forClass(ConsentItem.class);
        verify(consentItemRepository).save(saved.capture());
        assertThat(saved.getValue().getDescription()).isNull();
    }

    @Test
    void createIsForbiddenForANonOwner() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(9L)));

        ResponseEntity<?> response = service().createItem(1L, 5L, new ConsentItemRequestDTO("Clowns", null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        verify(consentItemRepository, never()).save(any());
    }

    // --- renameItem ---

    @Test
    void renameKeepsTheIdAndOrdering() {
        ConsentItem blood = item(10L, "Blood", 3);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(9L)));
        when(consentItemRepository.existsByCampaignId(1L)).thenReturn(true);
        when(consentItemRepository.findByIdAndCampaignId(10L, 1L)).thenReturn(Optional.of(blood));
        when(consentItemRepository.findByCampaignIdAndNameIgnoreCase(1L, "Gore")).thenReturn(Optional.empty());
        when(consentItemRepository.save(any(ConsentItem.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ResponseEntity<?> response =
                service().renameItem(1L, 9L, 10L, new ConsentItemRequestDTO("Gore", "new desc"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(blood.getId()).isEqualTo(10L);
        assertThat(blood.getOrdering()).isEqualTo(3);
        assertThat(blood.getName()).isEqualTo("Gore");
        assertThat(blood.getDescription()).isEqualTo("new desc");
    }

    @Test
    void renamingAnItemToItsOwnNameIsNotADuplicate() {
        ConsentItem blood = item(10L, "Blood", 1);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(9L)));
        when(consentItemRepository.existsByCampaignId(1L)).thenReturn(true);
        when(consentItemRepository.findByIdAndCampaignId(10L, 1L)).thenReturn(Optional.of(blood));
        when(consentItemRepository.findByCampaignIdAndNameIgnoreCase(1L, "Blood")).thenReturn(Optional.of(blood));
        when(consentItemRepository.save(any(ConsentItem.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ResponseEntity<?> response =
                service().renameItem(1L, 9L, 10L, new ConsentItemRequestDTO("Blood", "tweaked"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void renamingOntoAnotherItemsNameIsAConflict() {
        ConsentItem blood = item(10L, "Blood", 1);
        ConsentItem clowns = item(11L, "Clowns", 2);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(9L)));
        when(consentItemRepository.existsByCampaignId(1L)).thenReturn(true);
        when(consentItemRepository.findByIdAndCampaignId(10L, 1L)).thenReturn(Optional.of(blood));
        when(consentItemRepository.findByCampaignIdAndNameIgnoreCase(1L, "Clowns")).thenReturn(Optional.of(clowns));

        ResponseEntity<?> response =
                service().renameItem(1L, 9L, 10L, new ConsentItemRequestDTO("Clowns", null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        verify(consentItemRepository, never()).save(any());
    }

    @Test
    void renamingAnItemOfAnotherCampaignIs404() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(9L)));
        when(consentItemRepository.existsByCampaignId(1L)).thenReturn(true);
        when(consentItemRepository.findByIdAndCampaignId(999L, 1L)).thenReturn(Optional.empty());

        ResponseEntity<?> response =
                service().renameItem(1L, 9L, 999L, new ConsentItemRequestDTO("Gore", null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void renamingToABlankNameIsBadRequest() {
        ConsentItem blood = item(10L, "Blood", 1);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(9L)));
        when(consentItemRepository.existsByCampaignId(1L)).thenReturn(true);
        when(consentItemRepository.findByIdAndCampaignId(10L, 1L)).thenReturn(Optional.of(blood));

        ResponseEntity<?> response =
                service().renameItem(1L, 9L, 10L, new ConsentItemRequestDTO("  ", null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        verify(consentItemRepository, never()).save(any());
    }

    // --- deleteItem ---

    @Test
    void deleteRemovesTheItemAndEveryAnswerForIt() {
        ConsentItem blood = item(10L, "Blood", 1);
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(9L)));
        when(consentItemRepository.existsByCampaignId(1L)).thenReturn(true);
        when(consentItemRepository.findByIdAndCampaignId(10L, 1L)).thenReturn(Optional.of(blood));

        ResponseEntity<?> response = service().deleteItem(1L, 9L, 10L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        verify(consentSelectionRepository).deleteByItemId(10L);
        verify(consentItemRepository).delete(blood);
    }

    @Test
    void deleteIsForbiddenForANonOwner() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(9L)));

        ResponseEntity<?> response = service().deleteItem(1L, 5L, 10L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        verify(consentItemRepository, never()).delete(any());
    }

    @Test
    void deletingAnItemOfAnotherCampaignIs404() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(9L)));
        when(consentItemRepository.existsByCampaignId(1L)).thenReturn(true);
        when(consentItemRepository.findByIdAndCampaignId(999L, 1L)).thenReturn(Optional.empty());

        ResponseEntity<?> response = service().deleteItem(1L, 9L, 999L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        verify(consentSelectionRepository, never()).deleteByItemId(any());
    }
}
