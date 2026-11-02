package org.wolvitor.dtos.Backgrounds;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

// One equipment row of POST and PUT /backgrounds. A missing quantity means 1;
// itemIds needs at least one item, several make a choice of one.
@Getter
@Setter
@NoArgsConstructor
public class BackgroundEquipmentRequestDTO {
    private Integer quantity;
    private String label;
    private List<Long> itemIds;
}
