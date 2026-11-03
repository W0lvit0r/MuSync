package org.wolvitor.dtos.CharacterSheet;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.dtos.Backgrounds.BackgroundItemDTO;
import org.wolvitor.dtos.Classes.FeatureDTO;

import java.util.ArrayList;
import java.util.List;

// Part C2: a background the campaign can see, for the editor's Background tab.
@Getter
@Setter
@NoArgsConstructor
public class CatalogBackgroundDTO {
    private Long id;
    private String name;
    private boolean homebrew;
    private String description;
    private int gold;
    private List<FeatureDTO> features = new ArrayList<>();
    // In row order, which is the order of a draft's equipmentItemIds.
    private List<EquipmentRow> equipment = new ArrayList<>();

    // One item is fixed, several are a choice of one. Without an id: a row's
    // id is not stable (C1 P5).
    @Getter
    @Setter
    @NoArgsConstructor
    public static class EquipmentRow {
        private int quantity;
        private String label;
        private List<BackgroundItemDTO> items = new ArrayList<>();
    }
}
