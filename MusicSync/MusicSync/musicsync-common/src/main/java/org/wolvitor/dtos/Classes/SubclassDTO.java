package org.wolvitor.dtos.Classes;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

// One subclass, on its own (GET .../subclasses/{id}) or inside a
// SubclassGroupDTO. campaignId is null for a global (read-only) subclass.
// inherited is true when this subclass reached the response through a
// homebrew class's D9 inheritance from the global class it replaces --
// never true when the subclass is listed under its own parent class.
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class SubclassDTO {
    private Long id;
    private Long classId;
    private String className;
    private Long campaignId;
    private String name;
    private boolean inherited;
    private List<FeatureDTO> features;
}
