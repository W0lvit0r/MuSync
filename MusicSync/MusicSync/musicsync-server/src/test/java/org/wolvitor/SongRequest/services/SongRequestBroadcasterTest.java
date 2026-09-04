package org.wolvitor.SongRequest.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.wolvitor.MuSync.entities.MusicFile;
import org.wolvitor.SongRequest.entities.SongRequest;
import org.wolvitor.SongRequest.repos.SongRequestRepository;
import org.wolvitor.dtos.SongRequest.SongRequestDTO;
import org.wolvitor.dtos.SongRequest.SongRequestListDTO;
import org.wolvitor.enums.SourceType;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SongRequestBroadcasterTest {

    @Mock
    private SongRequestRepository songRequestRepository;

    @Mock
    private SongRequestDtoAssembler songRequestDtoAssembler;

    @Mock
    private SimpMessagingTemplate messagingTemplate;

    @InjectMocks
    private SongRequestBroadcaster songRequestBroadcaster;

    @Test
    void broadcastsTheCurrentPendingListToTheCampaignTopic() {
        MusicFile track = new MusicFile();
        track.setId(7L);
        track.setTitle("Song A");
        track.setArtist("Some Artist");
        SongRequest request = new SongRequest(50L, 1L, 5L, track, Instant.now());
        SongRequestDTO dto = new SongRequestDTO(50L, 5L, "Player One", 7L, "Song A", "Some Artist", SourceType.REMOTE, Instant.now());
        when(songRequestRepository.findByCampaignIdOrderByRequestedAtAsc(1L)).thenReturn(List.of(request));
        when(songRequestDtoAssembler.toDto(request)).thenReturn(dto);

        songRequestBroadcaster.broadcast(1L);

        ArgumentCaptor<SongRequestListDTO> payloadCaptor = ArgumentCaptor.forClass(SongRequestListDTO.class);
        verify(messagingTemplate).convertAndSend(eq("/topic/campaign/1/song-requests"), payloadCaptor.capture());
        assertThat(payloadCaptor.getValue().getRequests()).containsExactly(dto);
    }
}
