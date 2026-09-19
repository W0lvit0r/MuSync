package org.wolvitor.dtos.ConsentSheet;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.ConsentColor;

// One (topic, color) pair a player submits.
//
// The field is still called topicId even though it carries a ConsentItem id
// since MUSYNC-243. That is deliberate: renaming it would break every
// installed desktop client, which posts this field back verbatim from the
// sheet it fetched. Do not rename it.
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class ConsentSelectionRequestDTO {
    private Long topicId;
    private ConsentColor color;
}
