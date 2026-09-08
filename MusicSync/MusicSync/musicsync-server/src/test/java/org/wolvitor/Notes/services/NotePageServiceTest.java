package org.wolvitor.Notes.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.Notes.entities.NotePage;
import org.wolvitor.Notes.repos.NotePageRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.dtos.Notes.CreateNotePageRequestDTO;
import org.wolvitor.dtos.Notes.MoveNotePageRequestDTO;
import org.wolvitor.dtos.Notes.NotePageDTO;
import org.wolvitor.dtos.Notes.SetNoteVisibilityRequestDTO;
import org.wolvitor.dtos.Notes.UpdateNotePageRequestDTO;
import org.wolvitor.dtos.Notes.UploadNoteImageResponseDTO;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;
import org.wolvitor.enums.NoteVisibility;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotePageServiceTest {

    @Mock
    private NotePageRepository notePageRepository;

    @Mock
    private CampaignRepository campaignRepository;

    @Mock
    private NoteImageStorageService noteImageStorageService;

    private NotePageService notePageService;

    // ExtendWith(MockitoExtension) doesn't wire constructors, so build the
    // service by hand rather than via @InjectMocks - keeps the field order
    // irrelevant to the test.
    private NotePageService service() {
        return new NotePageService(notePageRepository, campaignRepository, noteImageStorageService);
    }

    private Campaign campaign() {
        return new Campaign(1L, "Test Campaign", "code", List.of(), null, List.of(), null);
    }

    private NotePage page(long id, Long parentPageId, int position, long ownerId, NoteVisibility visibility) {
        return new NotePage(id, 1L, ownerId, "Title " + id, "content", parentPageId, position, visibility, Instant.now());
    }

    // --- getTree ---

    @Test
    void getTreeCampaignNotFoundIs404() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.empty());
        notePageService = service();

        ResponseEntity<?> response = notePageService.getTree(1L, 5L, "personal");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void getTreeInvalidScopeIsBadRequest() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaign()));
        notePageService = service();

        ResponseEntity<?> response = notePageService.getTree(1L, 5L, "everyone");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void getTreePersonalReturnsOwnersOwnPagesAsNestedForest() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaign()));
        NotePage root1 = page(1L, null, 0, 5L, NoteVisibility.PRIVATE);
        NotePage root2 = page(2L, null, 1, 5L, NoteVisibility.PUBLIC);
        NotePage child = page(3L, 1L, 0, 5L, NoteVisibility.PRIVATE);
        when(notePageRepository.findByCampaignIdAndOwnerId(1L, 5L)).thenReturn(List.of(root1, root2, child));
        notePageService = service();

        ResponseEntity<?> response = notePageService.getTree(1L, 5L, "personal");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        @SuppressWarnings("unchecked")
        List<NotePageDTO> body = (List<NotePageDTO>) response.getBody();
        assertThat(body).hasSize(2);
        assertThat(body.get(0).getId()).isEqualTo(1L);
        assertThat(body.get(0).getChildren()).hasSize(1);
        assertThat(body.get(0).getChildren().get(0).getId()).isEqualTo(3L);
        assertThat(body.get(1).getId()).isEqualTo(2L);
        assertThat(body.get(1).getChildren()).isEmpty();
    }

    @Test
    void getTreePartyMergesPublicPagesAcrossOwners() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaign()));
        NotePage ownerFiveRoot = page(10L, null, 0, 5L, NoteVisibility.PUBLIC);
        NotePage ownerSixRoot = page(11L, null, 0, 6L, NoteVisibility.PUBLIC);
        NotePage ownerFiveChild = page(12L, 10L, 0, 5L, NoteVisibility.PUBLIC);
        when(notePageRepository.findByCampaignIdAndVisibility(1L, NoteVisibility.PUBLIC))
                .thenReturn(List.of(ownerFiveRoot, ownerSixRoot, ownerFiveChild));
        notePageService = service();

        ResponseEntity<?> response = notePageService.getTree(1L, 99L, "party");

        @SuppressWarnings("unchecked")
        List<NotePageDTO> body = (List<NotePageDTO>) response.getBody();
        assertThat(body).hasSize(2);
        assertThat(body.get(0).getId()).isEqualTo(10L);
        assertThat(body.get(0).getChildren()).extracting(NotePageDTO::getId).containsExactly(12L);
        assertThat(body.get(1).getId()).isEqualTo(11L);
    }

    // --- createPage ---

    @Test
    void createPageCampaignNotFoundIs404() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.empty());
        notePageService = service();

        ResponseEntity<?> response = notePageService.createPage(1L, 5L, new CreateNotePageRequestDTO("Title", null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void createPageBlankTitleIsBadRequest() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaign()));
        notePageService = service();

        ResponseEntity<?> response = notePageService.createPage(1L, 5L, new CreateNotePageRequestDTO(" ", null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void createPageParentNotFoundIs404() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaign()));
        when(notePageRepository.findById(9L)).thenReturn(Optional.empty());
        notePageService = service();

        ResponseEntity<?> response = notePageService.createPage(1L, 5L, new CreateNotePageRequestDTO("Title", 9L));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void createPageParentOwnedByAnotherPlayerIsBadRequest() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaign()));
        NotePage othersParent = page(9L, null, 0, 6L, NoteVisibility.PRIVATE);
        when(notePageRepository.findById(9L)).thenReturn(Optional.of(othersParent));
        notePageService = service();

        ResponseEntity<?> response = notePageService.createPage(1L, 5L, new CreateNotePageRequestDTO("Title", 9L));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void createPageAppendsAtEndOfSiblingsAndDefaultsToPrivate() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaign()));
        NotePage existingSibling = page(2L, null, 0, 5L, NoteVisibility.PRIVATE);
        when(notePageRepository.findByCampaignIdAndOwnerIdAndParentPageId(1L, 5L, null)).thenReturn(List.of(existingSibling));
        when(notePageRepository.save(any(NotePage.class))).thenAnswer(invocation -> {
            NotePage toSave = invocation.getArgument(0);
            toSave.setId(3L);
            return toSave;
        });
        notePageService = service();

        ResponseEntity<?> response = notePageService.createPage(1L, 5L, new CreateNotePageRequestDTO("New Page", null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        ArgumentCaptor<NotePage> captor = ArgumentCaptor.forClass(NotePage.class);
        verify(notePageRepository).save(captor.capture());
        assertThat(captor.getValue().getPosition()).isEqualTo(1);
        assertThat(captor.getValue().getVisibility()).isEqualTo(NoteVisibility.PRIVATE);
        assertThat(captor.getValue().getOwnerId()).isEqualTo(5L);
        NotePageDTO body = (NotePageDTO) response.getBody();
        assertThat(body.getTitle()).isEqualTo("New Page");
        assertThat(body.getChildren()).isEmpty();
    }

    // --- updatePage ---

    @Test
    void updatePagePageNotFoundIs404() {
        when(notePageRepository.findById(1L)).thenReturn(Optional.empty());
        notePageService = service();

        ResponseEntity<?> response = notePageService.updatePage(1L, 5L, 1L, new UpdateNotePageRequestDTO("New", null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void updatePageWrongOwnerIsForbidden() {
        NotePage existing = page(1L, null, 0, 5L, NoteVisibility.PRIVATE);
        when(notePageRepository.findById(1L)).thenReturn(Optional.of(existing));
        notePageService = service();

        ResponseEntity<?> response = notePageService.updatePage(1L, 6L, 1L, new UpdateNotePageRequestDTO("New", null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void updatePageNoFieldsIsBadRequest() {
        NotePage existing = page(1L, null, 0, 5L, NoteVisibility.PRIVATE);
        when(notePageRepository.findById(1L)).thenReturn(Optional.of(existing));
        notePageService = service();

        ResponseEntity<?> response = notePageService.updatePage(1L, 5L, 1L, new UpdateNotePageRequestDTO(null, null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void updatePageBlankTitleIsBadRequest() {
        NotePage existing = page(1L, null, 0, 5L, NoteVisibility.PRIVATE);
        when(notePageRepository.findById(1L)).thenReturn(Optional.of(existing));
        notePageService = service();

        ResponseEntity<?> response = notePageService.updatePage(1L, 5L, 1L, new UpdateNotePageRequestDTO(" ", null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void updatePageUpdatesTitleAndContent() {
        NotePage existing = page(1L, null, 0, 5L, NoteVisibility.PRIVATE);
        when(notePageRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(notePageRepository.save(any(NotePage.class))).thenAnswer(invocation -> invocation.getArgument(0));
        notePageService = service();

        ResponseEntity<?> response = notePageService.updatePage(1L, 5L, 1L,
                new UpdateNotePageRequestDTO("Renamed", "# Heading\n- bullet"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        NotePageDTO body = (NotePageDTO) response.getBody();
        assertThat(body.getTitle()).isEqualTo("Renamed");
        assertThat(body.getContent()).isEqualTo("# Heading\n- bullet");
    }

    // --- movePage ---

    @Test
    void movePagePageNotFoundIs404() {
        when(notePageRepository.findById(1L)).thenReturn(Optional.empty());
        notePageService = service();

        ResponseEntity<?> response = notePageService.movePage(1L, 5L, 1L, new MoveNotePageRequestDTO(null, 0));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void movePageWrongOwnerIsForbidden() {
        NotePage existing = page(1L, null, 0, 5L, NoteVisibility.PRIVATE);
        when(notePageRepository.findById(1L)).thenReturn(Optional.of(existing));
        notePageService = service();

        ResponseEntity<?> response = notePageService.movePage(1L, 6L, 1L, new MoveNotePageRequestDTO(null, 0));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void movePageNewParentOwnedByAnotherPlayerIsBadRequest() {
        NotePage existing = page(1L, null, 0, 5L, NoteVisibility.PRIVATE);
        NotePage othersPage = page(9L, null, 0, 6L, NoteVisibility.PRIVATE);
        when(notePageRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(notePageRepository.findById(9L)).thenReturn(Optional.of(othersPage));
        notePageService = service();

        ResponseEntity<?> response = notePageService.movePage(1L, 5L, 1L, new MoveNotePageRequestDTO(9L, 0));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void movePageIntoOwnDescendantIsBadRequest() {
        NotePage pageA = page(1L, null, 0, 5L, NoteVisibility.PRIVATE);
        NotePage pageB = page(2L, 1L, 0, 5L, NoteVisibility.PRIVATE);
        when(notePageRepository.findById(1L)).thenReturn(Optional.of(pageA));
        when(notePageRepository.findById(2L)).thenReturn(Optional.of(pageB));
        notePageService = service();

        ResponseEntity<?> response = notePageService.movePage(1L, 5L, 1L, new MoveNotePageRequestDTO(2L, 0));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void movePagePublicPageUnderPrivateParentIsConflict() {
        NotePage publicPage = page(1L, null, 0, 5L, NoteVisibility.PUBLIC);
        NotePage privateParent = page(9L, null, 0, 5L, NoteVisibility.PRIVATE);
        when(notePageRepository.findById(1L)).thenReturn(Optional.of(publicPage));
        when(notePageRepository.findById(9L)).thenReturn(Optional.of(privateParent));
        notePageService = service();

        ResponseEntity<?> response = notePageService.movePage(1L, 5L, 1L, new MoveNotePageRequestDTO(9L, 0));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void movePageReordersWithinSameParent() {
        NotePage moving = page(1L, null, 0, 5L, NoteVisibility.PRIVATE);
        NotePage sibling2 = page(2L, null, 1, 5L, NoteVisibility.PRIVATE);
        NotePage sibling3 = page(3L, null, 2, 5L, NoteVisibility.PRIVATE);
        when(notePageRepository.findById(1L)).thenReturn(Optional.of(moving));
        when(notePageRepository.findByCampaignIdAndOwnerIdAndParentPageId(1L, 5L, null))
                .thenReturn(List.of(moving, sibling2, sibling3));
        notePageService = service();

        ResponseEntity<?> response = notePageService.movePage(1L, 5L, 1L, new MoveNotePageRequestDTO(null, 2));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<NotePage>> captor = ArgumentCaptor.forClass(List.class);
        verify(notePageRepository).saveAll(captor.capture());
        List<NotePage> saved = captor.getValue();
        assertThat(saved).extracting(NotePage::getId).containsExactly(2L, 3L, 1L);
        assertThat(sibling2.getPosition()).isEqualTo(0);
        assertThat(sibling3.getPosition()).isEqualTo(1);
        assertThat(moving.getPosition()).isEqualTo(2);
    }

    @Test
    void movePageAcrossParentsRenumbersBothSiblingLists() {
        NotePage moving = page(4L, null, 0, 5L, NoteVisibility.PRIVATE);
        NotePage remainingOldSibling = page(5L, null, 1, 5L, NoteVisibility.PRIVATE);
        NotePage newParent = page(10L, null, 0, 5L, NoteVisibility.PRIVATE);
        when(notePageRepository.findById(4L)).thenReturn(Optional.of(moving));
        when(notePageRepository.findById(10L)).thenReturn(Optional.of(newParent));
        when(notePageRepository.findByCampaignIdAndOwnerIdAndParentPageId(1L, 5L, null))
                .thenReturn(List.of(moving, remainingOldSibling));
        when(notePageRepository.findByCampaignIdAndOwnerIdAndParentPageId(1L, 5L, 10L))
                .thenReturn(List.of());
        notePageService = service();

        ResponseEntity<?> response = notePageService.movePage(1L, 5L, 4L, new MoveNotePageRequestDTO(10L, 0));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(remainingOldSibling.getPosition()).isEqualTo(0);
        assertThat(moving.getPosition()).isEqualTo(0);
        assertThat(moving.getParentPageId()).isEqualTo(10L);
        verify(notePageRepository, times(2)).saveAll(anyList());
    }

    // --- setVisibility ---

    @Test
    void setVisibilityPageNotFoundIs404() {
        when(notePageRepository.findById(1L)).thenReturn(Optional.empty());
        notePageService = service();

        ResponseEntity<?> response = notePageService.setVisibility(1L, 5L, 1L, new SetNoteVisibilityRequestDTO(NoteVisibility.PUBLIC));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void setVisibilityWrongOwnerIsForbidden() {
        NotePage existing = page(1L, null, 0, 5L, NoteVisibility.PRIVATE);
        when(notePageRepository.findById(1L)).thenReturn(Optional.of(existing));
        notePageService = service();

        ResponseEntity<?> response = notePageService.setVisibility(1L, 6L, 1L, new SetNoteVisibilityRequestDTO(NoteVisibility.PUBLIC));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void setVisibilityMissingValueIsBadRequest() {
        NotePage existing = page(1L, null, 0, 5L, NoteVisibility.PRIVATE);
        when(notePageRepository.findById(1L)).thenReturn(Optional.of(existing));
        notePageService = service();

        ResponseEntity<?> response = notePageService.setVisibility(1L, 5L, 1L, new SetNoteVisibilityRequestDTO(null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void setVisibilityToPublicWithPrivateParentIsConflict() {
        NotePage child = page(2L, 1L, 0, 5L, NoteVisibility.PRIVATE);
        NotePage parent = page(1L, null, 0, 5L, NoteVisibility.PRIVATE);
        when(notePageRepository.findById(2L)).thenReturn(Optional.of(child));
        when(notePageRepository.findById(1L)).thenReturn(Optional.of(parent));
        notePageService = service();

        ResponseEntity<?> response = notePageService.setVisibility(1L, 5L, 2L, new SetNoteVisibilityRequestDTO(NoteVisibility.PUBLIC));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void setVisibilityToPublicWithPublicParentSucceeds() {
        NotePage child = page(2L, 1L, 0, 5L, NoteVisibility.PRIVATE);
        NotePage parent = page(1L, null, 0, 5L, NoteVisibility.PUBLIC);
        when(notePageRepository.findById(2L)).thenReturn(Optional.of(child));
        when(notePageRepository.findById(1L)).thenReturn(Optional.of(parent));
        when(notePageRepository.save(any(NotePage.class))).thenAnswer(invocation -> invocation.getArgument(0));
        notePageService = service();

        ResponseEntity<?> response = notePageService.setVisibility(1L, 5L, 2L, new SetNoteVisibilityRequestDTO(NoteVisibility.PUBLIC));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((NotePageDTO) response.getBody()).getVisibility()).isEqualTo(NoteVisibility.PUBLIC);
    }

    @Test
    void setVisibilityToPublicAtTopLevelSucceeds() {
        NotePage root = page(1L, null, 0, 5L, NoteVisibility.PRIVATE);
        when(notePageRepository.findById(1L)).thenReturn(Optional.of(root));
        when(notePageRepository.save(any(NotePage.class))).thenAnswer(invocation -> invocation.getArgument(0));
        notePageService = service();

        ResponseEntity<?> response = notePageService.setVisibility(1L, 5L, 1L, new SetNoteVisibilityRequestDTO(NoteVisibility.PUBLIC));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void setVisibilityToPrivateWithPublicChildIsConflict() {
        NotePage parent = page(1L, null, 0, 5L, NoteVisibility.PUBLIC);
        NotePage publicChild = page(2L, 1L, 0, 5L, NoteVisibility.PUBLIC);
        when(notePageRepository.findById(1L)).thenReturn(Optional.of(parent));
        when(notePageRepository.findByParentPageId(1L)).thenReturn(List.of(publicChild));
        notePageService = service();

        ResponseEntity<?> response = notePageService.setVisibility(1L, 5L, 1L, new SetNoteVisibilityRequestDTO(NoteVisibility.PRIVATE));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void setVisibilityToPrivateWithOnlyPrivateChildrenSucceeds() {
        NotePage parent = page(1L, null, 0, 5L, NoteVisibility.PUBLIC);
        NotePage privateChild = page(2L, 1L, 0, 5L, NoteVisibility.PRIVATE);
        when(notePageRepository.findById(1L)).thenReturn(Optional.of(parent));
        when(notePageRepository.findByParentPageId(1L)).thenReturn(List.of(privateChild));
        when(notePageRepository.save(any(NotePage.class))).thenAnswer(invocation -> invocation.getArgument(0));
        notePageService = service();

        ResponseEntity<?> response = notePageService.setVisibility(1L, 5L, 1L, new SetNoteVisibilityRequestDTO(NoteVisibility.PRIVATE));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    // --- deletePage ---

    @Test
    void deletePagePageNotFoundIs404() {
        when(notePageRepository.findById(1L)).thenReturn(Optional.empty());
        notePageService = service();

        ResponseEntity<?> response = notePageService.deletePage(1L, 5L, 1L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void deletePageWrongOwnerIsForbidden() {
        NotePage existing = page(1L, null, 0, 5L, NoteVisibility.PRIVATE);
        when(notePageRepository.findById(1L)).thenReturn(Optional.of(existing));
        notePageService = service();

        ResponseEntity<?> response = notePageService.deletePage(1L, 6L, 1L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void deletePageCascadesToDescendantsAndRenumbersRemainingSiblings() {
        NotePage root = page(1L, null, 0, 5L, NoteVisibility.PRIVATE);
        NotePage child = page(2L, 1L, 0, 5L, NoteVisibility.PRIVATE);
        NotePage grandchild = page(3L, 2L, 0, 5L, NoteVisibility.PRIVATE);
        NotePage remainingSibling = page(4L, null, 1, 5L, NoteVisibility.PRIVATE);
        when(notePageRepository.findById(1L)).thenReturn(Optional.of(root));
        when(notePageRepository.findByParentPageId(1L)).thenReturn(List.of(child));
        when(notePageRepository.findByParentPageId(2L)).thenReturn(List.of(grandchild));
        when(notePageRepository.findByParentPageId(3L)).thenReturn(List.of());
        when(notePageRepository.findByCampaignIdAndOwnerIdAndParentPageId(1L, 5L, null))
                .thenReturn(List.of(root, remainingSibling));
        notePageService = service();

        ResponseEntity<?> response = notePageService.deletePage(1L, 5L, 1L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<NotePage>> deleteCaptor = ArgumentCaptor.forClass(List.class);
        verify(notePageRepository).deleteAll(deleteCaptor.capture());
        assertThat(deleteCaptor.getValue()).extracting(NotePage::getId).containsExactlyInAnyOrder(1L, 2L, 3L);
        assertThat(remainingSibling.getPosition()).isEqualTo(0);
    }

    // --- uploadImage ---

    @Test
    void uploadImageSuccessReturns201WithUrl() throws Exception {
        NotePage page = page(2, null, 0, 5, NoteVisibility.PRIVATE);
        when(notePageRepository.findById(2L)).thenReturn(Optional.of(page));
        MultipartFile file = new MockMultipartFile("file", "x.png", "image/png", "bytes".getBytes());
        when(noteImageStorageService.store(file)).thenReturn("https://cdn.test/notes-images/abc.png");
        notePageService = service();

        ResponseEntity<?> response = notePageService.uploadImage(1L, 5L, 2L, file);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(((UploadNoteImageResponseDTO) response.getBody()).getUrl())
                .isEqualTo("https://cdn.test/notes-images/abc.png");
    }

    @Test
    void uploadImageNonOwnerIsForbidden() {
        NotePage page = page(2, null, 0, 5, NoteVisibility.PRIVATE);
        when(notePageRepository.findById(2L)).thenReturn(Optional.of(page));
        notePageService = service();

        ResponseEntity<?> response = notePageService.uploadImage(
                1L, 6L, 2L, new MockMultipartFile("file", "x.png", "image/png", "bytes".getBytes()));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void uploadImageMissingPageIs404() {
        when(notePageRepository.findById(2L)).thenReturn(Optional.empty());
        notePageService = service();

        ResponseEntity<?> response = notePageService.uploadImage(
                1L, 5L, 2L, new MockMultipartFile("file", "x.png", "image/png", "bytes".getBytes()));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void uploadImageInvalidFileIsBadRequestWithStorageServicesMessage() throws Exception {
        NotePage page = page(2, null, 0, 5, NoteVisibility.PRIVATE);
        when(notePageRepository.findById(2L)).thenReturn(Optional.of(page));
        MultipartFile file = new MockMultipartFile("file", "big.png", "image/png", "bytes".getBytes());
        when(noteImageStorageService.store(file)).thenThrow(new InvalidImageException("Image is larger than 5MB."));
        notePageService = service();

        ResponseEntity<?> response = notePageService.uploadImage(1L, 5L, 2L, file);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(((Map<?, ?>) response.getBody()).get("message")).isEqualTo("Image is larger than 5MB.");
    }
}
