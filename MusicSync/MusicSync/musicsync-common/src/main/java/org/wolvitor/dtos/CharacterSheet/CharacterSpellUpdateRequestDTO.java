package org.wolvitor.dtos.CharacterSheet;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.Optional;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CharacterSpellUpdateRequestDTO {
    private Boolean known;
    private Boolean prepared;
    // Three wire states, same shape as SpellRequestDTO.saveAbility /
    // ArmorStatsRequestDTO.ability -- a plain Long would collapse two of
    // them. No field initializer, deliberately:
    //   - key absent      -> null            -> caller didn't say; resolve
    //                                            the (character, spell) row
    //                                            if there's exactly one, 400
    //                                            if there's more than one.
    //   - "classId": null -> Optional.empty() -> the row with NO class link
    //                                            (a legacy row predating the
    //                                            character_class_id column).
    //   - "classId": 5    -> Optional.of(5L)  -> exactly the row prepared
    //                                            through class entry 5.
    // See CharacterSpellService.updateCharacterSpell and task-4-brief.md:
    // a character holding both a class-less row and a classed row for the
    // same spell can only address the class-less one if absent and explicit
    // null are distinguishable.
    private Optional<Long> classId;
}
