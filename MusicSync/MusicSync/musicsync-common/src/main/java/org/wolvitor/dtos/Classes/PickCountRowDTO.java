package org.wolvitor.dtos.Classes;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// One row of a CHOICE feature's step table (Subclasses D4), on the wire in
// both directions: from `level` on, the player picks `picks` options.
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PickCountRowDTO {
    private Integer level;
    private Integer picks;
}
