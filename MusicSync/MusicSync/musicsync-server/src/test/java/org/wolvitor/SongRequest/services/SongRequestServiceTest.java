package org.wolvitor.SongRequest.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.wolvitor.MuSync.entities.LocalMusicFile;
import org.wolvitor.MuSync.entities.MusicFile;
import org.wolvitor.MuSync.entities.MusicTrack;
import org.wolvitor.MuSync.repos.MusicTrackRepository;
import org.wolvitor.SongRequest.entities.SongRequest;
import org.wolvitor.SongRequest.repos.SongRequestRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.User;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.dtos.SongRequest.CreateSongRequestDTO;
import org.wolvitor.dtos.SongRequest.SongRequestDTO;
import org.wolvitor.enums.SourceType;
import org.wolvitor.events.MusicEvent;

import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SongRequestServiceTest {

    @Mock
    private SongRequestRepository songRequestRepository;

    @Mock
    private MusicTrackRepository musicTrackRepository;

    @Mock
    private CampaignRepository campaignRepository;

    @Mock
    private SongRequestBroadcaster songRequestBroadcaster;

    @Mock
    private SongRequestDtoAssembler songRequestDtoAssembler;

    @Mock
    private SimpMessagingTemplate messagingTemplate;

    @InjectMocks
    private SongRequestService songRequestService;

    private Campaign campaignWithOwner(long ownerId) {
        User owner = new User(ownerId, "DM", "dm@example.invalid", null, null, true, null, null);
        return new Campaign(1L, "Test Campaign", "code", Collections.singletonList(owner), owner, Collections.emptyList(), null);
    }

    private MusicFile remoteTrack() {
        MusicFile file = new MusicFile();
        file.setId(7L);
        file.setTitle("Song A");
        file.setFileName("song-a.ogg");
        file.setArtist("Some Artist");
        return file;
    }

    // --- create ---

    @Test
    void createSavesRequestAndBroadcastsTheList() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(musicTrackRepository.findById(7L)).thenReturn(Optional.of(remoteTrack()));
        when(songRequestRepository.save(any(SongRequest.class))).thenAnswer(i -> {
            SongRequest r = i.getArgument(0);
            r.setId(50L);
            return r;
        });
        SongRequestDTO expectedDto = new SongRequestDTO(50L, 5L, "Player One", 7L, "Song A", "Some Artist", SourceType.REMOTE, Instant.now());
        when(songRequestDtoAssembler.toDto(any(SongRequest.class))).thenReturn(expectedDto);

        ResponseEntity<?> response = songRequestService.create(1L, 5L, new CreateSongRequestDTO(7L));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).isSameAs(expectedDto);
        verify(songRequestBroadcaster).broadcast(1L);
    }

    @Test
    void createMissingMusicTrackIdIsBadRequest() {
        ResponseEntity<?> response = songRequestService.create(1L, 5L, new CreateSongRequestDTO(null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void createCampaignNotFoundIs404() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.empty());

        ResponseEntity<?> response = songRequestService.create(1L, 5L, new CreateSongRequestDTO(7L));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void createUnknownMusicTrackIs404() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(musicTrackRepository.findById(7L)).thenReturn(Optional.empty());

        ResponseEntity<?> response = songRequestService.create(1L, 5L, new CreateSongRequestDTO(7L));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void createLocalTrackFromAnotherCampaignIs404() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        Campaign otherCampaign = new Campaign(2L, "Other Campaign", "code2", Collections.emptyList(), null, Collections.emptyList(), null);
        LocalMusicFile foreignLocalTrack = new LocalMusicFile(otherCampaign);
        when(musicTrackRepository.findById(7L)).thenReturn(Optional.of(foreignLocalTrack));

        ResponseEntity<?> response = songRequestService.create(1L, 5L, new CreateSongRequestDTO(7L));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    // --- listPending ---

    @Test
    void listPendingByDmReturnsRequestsOldestFirst() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        SongRequest request = new SongRequest(50L, 1L, 5L, remoteTrack(), Instant.now());
        when(songRequestRepository.findByCampaignIdOrderByRequestedAtAsc(1L)).thenReturn(List.of(request));
        when(songRequestDtoAssembler.toDto(request))
                .thenReturn(new SongRequestDTO(50L, 5L, "Player One", 7L, "Song A", "Some Artist", SourceType.REMOTE, Instant.now()));

        ResponseEntity<?> response = songRequestService.listPending(1L, 99L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((List<?>) response.getBody()).hasSize(1);
    }

    @Test
    void listPendingByNonDmIsForbidden() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));

        ResponseEntity<?> response = songRequestService.listPending(1L, 5L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    // --- decline ---

    @Test
    void declineByDmDeletesTheRequestAndBroadcasts() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        SongRequest request = new SongRequest(50L, 1L, 5L, remoteTrack(), Instant.now());
        when(songRequestRepository.findByIdAndCampaignId(50L, 1L)).thenReturn(Optional.of(request));

        ResponseEntity<?> response = songRequestService.decline(1L, 50L, 99L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        verify(songRequestRepository).delete(request);
        verify(songRequestBroadcaster).broadcast(1L);
    }

    @Test
    void declineByNonDmIsForbidden() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));

        ResponseEntity<?> response = songRequestService.decline(1L, 50L, 5L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void declineUnknownRequestIs404() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(songRequestRepository.findByIdAndCampaignId(50L, 1L)).thenReturn(Optional.empty());

        ResponseEntity<?> response = songRequestService.decline(1L, 50L, 99L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    // --- play ---

    @Test
    void playByDmBroadcastsMusicEventDeletesRequestAndBroadcastsList() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        SongRequest request = new SongRequest(50L, 1L, 5L, remoteTrack(), Instant.now());
        when(songRequestRepository.findByIdAndCampaignId(50L, 1L)).thenReturn(Optional.of(request));

        ResponseEntity<?> response = songRequestService.play(1L, 50L, 99L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        ArgumentCaptor<MusicEvent> eventCaptor = ArgumentCaptor.forClass(MusicEvent.class);
        verify(messagingTemplate).convertAndSend(eq("/topic/campaign/1/music"), eventCaptor.capture());
        MusicEvent event = eventCaptor.getValue();
        assertThat(event.getAction()).isEqualTo("PLAY");
        assertThat(event.getTrackName()).isEqualTo("Song A");
        assertThat(event.getArtist()).isEqualTo("Some Artist");
        assertThat(event.isForceNoResume()).isFalse();
        verify(songRequestRepository).delete(request);
        verify(songRequestBroadcaster).broadcast(1L);
    }

    @Test
    void playByNonDmIsForbidden() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));

        ResponseEntity<?> response = songRequestService.play(1L, 50L, 5L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        verifyNoInteractions(messagingTemplate);
    }

    @Test
    void playUnknownRequestIs404() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(songRequestRepository.findByIdAndCampaignId(50L, 1L)).thenReturn(Optional.empty());

        ResponseEntity<?> response = songRequestService.play(1L, 50L, 99L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}
