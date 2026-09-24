package org.wolvitor.dtos.CharacterSheet;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

// One feat on the character (D18, read-only). featName is the raw PDF text;
// linkedFeatName the linked feat's current name (A9, D21); picks in tree order.
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CharacterFeatDTO {
    private Long id;
    private String featName;
    private Long featId;
    private String linkedFeatName;
    private boolean linked;
    private List<CharacterFeatPickDTO> picks;
}
