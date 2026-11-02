package org.wolvitor.dtos.Backgrounds;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// One catalogue item an equipment row offers.
@Getter
@Setter
@NoArgsConstructor
public class BackgroundItemDTO {
    private Long id;
    private String name;
}
