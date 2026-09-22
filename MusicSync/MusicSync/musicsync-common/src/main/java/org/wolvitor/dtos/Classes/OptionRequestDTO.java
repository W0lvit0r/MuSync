package org.wolvitor.dtos.Classes;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.RegainAt;

// Body of POST .../features/{choiceId}/options (Subclasses D2). No level and
// no kind: an OPTION always takes its CHOICE parent's level.
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class OptionRequestDTO {
    private String name;
    private String description;
    private Integer maxUses;
    private RegainAt regainAt;
}
