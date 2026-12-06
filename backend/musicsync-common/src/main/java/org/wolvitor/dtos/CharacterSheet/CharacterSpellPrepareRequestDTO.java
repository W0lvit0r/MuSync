package org.wolvitor.dtos.CharacterSheet;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Body of PUT /{campaignId}/characters/{characterId}/spells/{spellId}: the
// class entry this spell is being prepared through. New DTO, no existing
// positional callers, so a plain @AllArgsConstructor is safe here.
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class CharacterSpellPrepareRequestDTO {
    private Long classId;
}
