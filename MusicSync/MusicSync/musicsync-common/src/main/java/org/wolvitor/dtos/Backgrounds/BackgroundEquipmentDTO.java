package org.wolvitor.dtos.Backgrounds;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

// One starting-equipment row: one item is fixed, several are a choice of one.
// The id is not stable: a PUT replaces the whole list (P5).
@Getter
@Setter
@NoArgsConstructor
public class BackgroundEquipmentDTO {
    private Long id;
    private int quantity;
    private String label;
    private List<BackgroundItemDTO> items;
}
