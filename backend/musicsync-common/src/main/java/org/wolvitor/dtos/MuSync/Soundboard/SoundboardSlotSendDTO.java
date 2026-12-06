package org.wolvitor.dtos.MuSync.Soundboard;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class SoundboardSlotSendDTO {
    private Long relativeId;

    private String label;

    private SoundboardTrackDTO sound;

    private String color;
}
