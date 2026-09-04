package org.wolvitor.SongRequest.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.wolvitor.MuSync.entities.LocalMusicFile;
import org.wolvitor.MuSync.entities.MusicTrack;
import org.wolvitor.SongRequest.entities.SongRequest;
import org.wolvitor.common.repos.UserRepository;
import org.wolvitor.dtos.SongRequest.SongRequestDTO;
import org.wolvitor.enums.SourceType;

@Component
@RequiredArgsConstructor
public class SongRequestDtoAssembler {

    private final UserRepository userRepository;

    public SongRequestDTO toDto(SongRequest request) {
        MusicTrack track = request.getMusicTrack();
        String requesterName = userRepository.findById(request.getRequestedByUserId())
                .map(user -> user.getName())
                .orElse("Unknown");
        SourceType sourceType = track instanceof LocalMusicFile ? SourceType.LOCAL : SourceType.REMOTE;

        return new SongRequestDTO(
                request.getId(),
                request.getRequestedByUserId(),
                requesterName,
                track.getId(),
                track.getTitle(),
                track.getArtist(),
                sourceType,
                request.getRequestedAt());
    }
}
