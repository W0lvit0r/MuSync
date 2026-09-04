package org.wolvitor.SongRequest.repos;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.wolvitor.MuSync.entities.MusicFile;
import org.wolvitor.MuSync.repos.MusicFileRepository;
import org.wolvitor.SongRequest.entities.SongRequest;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class SongRequestRepositoryTest {

    @Autowired
    private SongRequestRepository songRequestRepository;

    @Autowired
    private MusicFileRepository musicFileRepository;

    private MusicFile track(String title) {
        MusicFile file = new MusicFile();
        file.setTitle(title);
        file.setFileName(title + ".ogg");
        file.setArtist("Some Artist");
        return musicFileRepository.save(file);
    }

    @Test
    void findsRequestsForACampaignOrderedByRequestedAtAscending() {
        MusicFile trackA = track("Song A");
        MusicFile trackB = track("Song B");
        songRequestRepository.save(new SongRequest(null, 1L, 10L, trackB, Instant.parse("2026-01-01T12:00:00Z")));
        songRequestRepository.save(new SongRequest(null, 1L, 11L, trackA, Instant.parse("2026-01-01T10:00:00Z")));
        songRequestRepository.save(new SongRequest(null, 2L, 12L, trackA, Instant.parse("2026-01-01T09:00:00Z")));

        List<SongRequest> found = songRequestRepository.findByCampaignIdOrderByRequestedAtAsc(1L);

        assertThat(found).hasSize(2);
        assertThat(found.get(0).getMusicTrack().getTitle()).isEqualTo("Song A");
        assertThat(found.get(1).getMusicTrack().getTitle()).isEqualTo("Song B");
    }

    @Test
    void findsByIdScopedToCampaign() {
        MusicFile trackA = track("Song A");
        SongRequest saved = songRequestRepository.save(new SongRequest(null, 1L, 10L, trackA, Instant.now()));

        Optional<SongRequest> found = songRequestRepository.findByIdAndCampaignId(saved.getId(), 1L);
        Optional<SongRequest> wrongCampaign = songRequestRepository.findByIdAndCampaignId(saved.getId(), 99L);

        assertThat(found).isPresent();
        assertThat(wrongCampaign).isEmpty();
    }
}
