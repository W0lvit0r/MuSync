package org.wolvitor.dtos.Classes;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

// GET /{campaignId}/subclasses (A2): one group per readable class that has
// a SUBCLASS_SELECTION feature, carrying that class's effective subclass
// set (SubclassCatalog.effectiveSet). Both the Subclasses view and the
// class-entry subclass dropdown consume this same shape.
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class SubclassGroupDTO {
    private Long classId;
    private String className;
    private Long classCampaignId;
    private String selectionFeatureName;
    private int selectionLevel;
    private List<SubclassDTO> subclasses;
}
