package org.wolvitor.dtos.ConsentSheet;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Create and rename share one body. `description` is optional and may be null
// or blank - a DM adding a topic in a hurry only supplies a name.
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class ConsentItemRequestDTO {
    private String name;
    private String description;
}
