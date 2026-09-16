package org.wolvitor.dtos.ConsentSheet;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class UpsertConsentSheetRequestDTO {
    private List<ConsentSelectionRequestDTO> selections;
}
