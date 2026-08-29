package org.wolvitor.events;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Getter
public class MusicEvent {
    //TODO: Hier noch 'ne schöne ID rein? Relativ zur Playlist?
    private String action; // "PLAY", "PAUSE", "STOP"
    private String trackName;
    private String artist;
    private boolean forceNoResume;
}
