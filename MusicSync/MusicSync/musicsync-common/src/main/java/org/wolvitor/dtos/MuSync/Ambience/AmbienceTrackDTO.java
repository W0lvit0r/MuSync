package org.wolvitor.dtos.MuSync.Ambience;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.SourceType;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class AmbienceTrackDTO {
    private Long id;
    private String title;
    private String filepath; //Each fo them points to {musicsync.music-dir}/{title}.mp3
    private String artist;
    private SourceType sourceType;
}