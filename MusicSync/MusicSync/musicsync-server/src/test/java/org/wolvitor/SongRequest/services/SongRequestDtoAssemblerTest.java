package org.wolvitor.SongRequest.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.wolvitor.MuSync.entities.LocalMusicFile;
import org.wolvitor.MuSync.entities.MusicFile;
import org.wolvitor.SongRequest.entities.SongRequest;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.User;
import org.wolvitor.common.repos.UserRepository;
import org.wolvitor.dtos.SongRequest.SongRequestDTO;
import org.wolvitor.enums.SourceType;

import java.time.Instant;
import java.util.Collections;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SongRequestDtoAssemblerTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private SongRequestDtoAssembler assembler;

    private MusicFile remoteTrack() {
        MusicFile file = new MusicFile();
        file.setId(7L);
        file.setTitle("Song A");
        file.setFileName("song-a.ogg");
        file.setArtist("Some Artist");
        return file;
    }

    @Test
    void mapsARemoteTrackRequestAndResolvesTheRequesterName() {
        Instant requestedAt = Instant.parse("2026-01-01T10:00:00Z");
        SongRequest request = new SongRequest(50L, 1L, 5L, remoteTrack(), requestedAt);
        when(userRepository.findById(5L)).thenReturn(Optional.of(new User(5L, "Player One", "p1@example.invalid", null, null, true, null, null)));

        SongRequestDTO dto = assembler.toDto(request);

        assertThat(dto.getId()).isEqualTo(50L);
        assertThat(dto.getRequestedByUserId()).isEqualTo(5L);
        assertThat(dto.getRequestedByName()).isEqualTo("Player One");
        assertThat(dto.getMusicTrackId()).isEqualTo(7L);
        assertThat(dto.getTitle()).isEqualTo("Song A");
        assertThat(dto.getArtist()).isEqualTo("Some Artist");
        assertThat(dto.getSourceType()).isEqualTo(SourceType.REMOTE);
        assertThat(dto.getRequestedAt()).isEqualTo(requestedAt);
    }

    @Test
    void mapsALocalTrackRequestWithLocalSourceType() {
        Campaign campaign = new Campaign(1L, "Test Campaign", "code", Collections.emptyList(), null, Collections.emptyList(), null);
        LocalMusicFile localTrack = new LocalMusicFile(campaign);
        localTrack.setId(8L);
        localTrack.setTitle("Local Song");
        localTrack.setFileName("local-song.ogg");
        localTrack.setArtist("Local Artist");
        SongRequest request = new SongRequest(51L, 1L, 5L, localTrack, Instant.now());
        when(userRepository.findById(5L)).thenReturn(Optional.of(new User(5L, "Player One", "p1@example.invalid", null, null, true, null, null)));

        SongRequestDTO dto = assembler.toDto(request);

        assertThat(dto.getSourceType()).isEqualTo(SourceType.LOCAL);
    }

    @Test
    void fallsBackToUnknownNameWhenRequesterNoLongerExists() {
        SongRequest request = new SongRequest(50L, 1L, 5L, remoteTrack(), Instant.now());
        when(userRepository.findById(5L)).thenReturn(Optional.empty());

        SongRequestDTO dto = assembler.toDto(request);

        assertThat(dto.getRequestedByName()).isEqualTo("Unknown");
    }
}
