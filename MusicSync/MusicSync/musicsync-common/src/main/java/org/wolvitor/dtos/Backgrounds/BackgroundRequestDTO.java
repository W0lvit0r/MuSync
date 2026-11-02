package org.wolvitor.dtos.Backgrounds;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

// POST and PUT /backgrounds. On POST a missing gold means 0 and missing
// equipment means none. PUT is a full replace: gold and equipment are
// required, [] for no equipment.
@Getter
@Setter
@NoArgsConstructor
public class BackgroundRequestDTO {
    private String name;
    private String description;
    private Integer gold;
    private List<BackgroundEquipmentRequestDTO> equipment;
}
