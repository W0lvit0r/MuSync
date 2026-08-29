package org.wolvitor.dtos.Campaign;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.dtos.MuSync.Playlists.MinimalLocalMusicFileDTO;

import java.util.List;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class SyncDTO {
    List<MinimalLocalMusicFileDTO> musicTitles;
    List<String> ambienceTitles;
    List<String> soundboardTitles;
}
