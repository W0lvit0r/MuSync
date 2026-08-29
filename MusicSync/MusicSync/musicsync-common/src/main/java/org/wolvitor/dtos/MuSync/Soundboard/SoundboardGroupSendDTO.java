package org.wolvitor.dtos.MuSync.Soundboard;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class SoundboardGroupSendDTO {
    private Long id;
    
    private String name;

    private List<SoundboardSlotSendDTO> slots;
}
