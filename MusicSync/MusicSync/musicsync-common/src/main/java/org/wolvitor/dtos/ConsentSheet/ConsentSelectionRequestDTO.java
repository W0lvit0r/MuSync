package org.wolvitor.dtos.ConsentSheet;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.ConsentColor;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class ConsentSelectionRequestDTO {
    private Long topicId;
    private ConsentColor color;
}
