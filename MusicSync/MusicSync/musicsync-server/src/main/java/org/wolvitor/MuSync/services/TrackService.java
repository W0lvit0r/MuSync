package org.wolvitor.MuSync.services;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.MuSync.entities.LocalMusicFile;
import org.wolvitor.MuSync.entities.MusicFile;
import org.wolvitor.MuSync.entities.MusicTrack;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.MuSync.repos.MusicTrackRepository;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

@Service
@RequiredArgsConstructor
public class TrackService {

    @Autowired
    private final MusicTrackRepository musicTrackRepository;

    @Autowired
    private final CampaignRepository campaignRepository;

    // --- CREATE REMOTE ---
    public MusicFile createRemoteTrack(
            String title,
            String artist,
            String fileName,
            long size,
            long lastModified
    ) {
        MusicFile track = new MusicFile(title, size, artist, LocalDateTime.now().toEpochSecond(ZoneOffset.ofHours(1)));
        track.setFileName(fileName);
        track.setLastModified(lastModified);
        return musicTrackRepository.save(track);
    }

    // --- CREATE LOCAL ---
    public LocalMusicFile createLocalTrack(
            String title,
            String fileName,
            Long campaignId
    ) {
        Campaign campaign = campaignRepository.findById(campaignId)
                .orElseThrow();

        LocalMusicFile track = new LocalMusicFile(campaign);
        track.setFileName(fileName);
        track.setTitle(title);

        return musicTrackRepository.save(track);
    }

    public MusicTrack findById(Long id) {
        return musicTrackRepository.findById(id).orElseThrow(() -> new RuntimeException("Track not found."));
    }

}

