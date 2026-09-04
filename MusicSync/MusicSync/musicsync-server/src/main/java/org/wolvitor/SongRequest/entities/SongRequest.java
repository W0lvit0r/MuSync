package org.wolvitor.SongRequest.entities;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.MuSync.entities.MusicTrack;

import java.time.Instant;

@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "song_requests")
public class SongRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long campaignId;

    private Long requestedByUserId;

    @ManyToOne
    @JoinColumn(name = "music_track_id")
    private MusicTrack musicTrack;

    private Instant requestedAt;
}
