package org.wolvitor.dtos.MuSync.Playlists;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class PlaylistSendDTO {
    private Long id;

    private String name;

    private List<MusicTrackDTO> songs;
}
