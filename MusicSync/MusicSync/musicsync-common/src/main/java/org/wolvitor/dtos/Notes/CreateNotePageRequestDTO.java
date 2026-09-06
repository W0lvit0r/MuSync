package org.wolvitor.dtos.Notes;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class CreateNotePageRequestDTO {
    private String title;
    private Long parentPageId;
}
