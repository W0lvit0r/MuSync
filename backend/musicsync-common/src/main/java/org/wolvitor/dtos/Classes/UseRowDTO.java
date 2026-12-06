package org.wolvitor.dtos.Classes;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// One level's worth of a Feature's max-uses step table (seeding spec D3),
// mirroring PickCountRowDTO. A null maxUses means UNLIMITED (Archdruid),
// never zero.
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class UseRowDTO {
    private Integer level;
    private Integer maxUses;
}
