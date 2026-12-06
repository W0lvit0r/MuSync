package org.wolvitor.dtos.CharacterSheet;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Part C2 P4: a proficiency taken in place of a background proficiency the
// character already has: exactly one replaced and one replacement, of the same
// kind (skill or tool).
@Getter
@Setter
@NoArgsConstructor
public class BackgroundReplacementDTO {
    private Long replacedSkillId;
    private String replacedTool;
    private Long replacementSkillId;
    private String replacementTool;
}
