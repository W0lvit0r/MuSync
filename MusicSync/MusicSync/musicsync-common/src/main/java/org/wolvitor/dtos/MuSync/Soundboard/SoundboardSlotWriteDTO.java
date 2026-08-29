package org.wolvitor.dtos.MuSync.Soundboard;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class SoundboardSlotWriteDTO {
    private Long relativeId;

    private String label;

    private Long soundId;

    private String color;
}
