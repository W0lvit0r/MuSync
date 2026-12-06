package org.wolvitor.dtos.MuSync.Ambience;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class AmbienceSlotSendDTO {
    private Long relativeId;

    private String label;

    private AmbienceTrackDTO sound;

    private String color;
}
