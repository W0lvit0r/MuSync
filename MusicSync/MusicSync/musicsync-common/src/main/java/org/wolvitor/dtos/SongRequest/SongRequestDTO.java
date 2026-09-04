package org.wolvitor.dtos.SongRequest;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.SourceType;

import java.time.Instant;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class SongRequestDTO {
    private Long id;
    private Long requestedByUserId;
    private String requestedByName;
    private Long musicTrackId;
    private String title;
    private String artist;
    private SourceType sourceType;
    private Instant requestedAt;
}
