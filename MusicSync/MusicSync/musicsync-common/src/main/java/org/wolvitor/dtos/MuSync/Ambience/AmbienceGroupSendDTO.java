package org.wolvitor.dtos.MuSync.Ambience;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class AmbienceGroupSendDTO {
    private Long id;

    private String name;

    private List<AmbienceSlotSendDTO> slots;
}
