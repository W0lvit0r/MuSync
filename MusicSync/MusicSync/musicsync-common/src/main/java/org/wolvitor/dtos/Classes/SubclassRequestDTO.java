package org.wolvitor.dtos.Classes;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Body for POST/PUT .../subclasses. PUT (renameSubclass) reads only name --
// classId is ignored there since a subclass never moves to another class.
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class SubclassRequestDTO {
    private Long classId;
    private String name;
}
