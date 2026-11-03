package org.wolvitor.dtos.CharacterSheet;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AlignmentEnum;
import org.wolvitor.enums.SizeEnum;

import java.util.List;
import java.util.Map;

// The whole character editor state, sent once on "Finish".
@Getter
@Setter
@NoArgsConstructor
public class CharacterDraftDTO {
    private String name;
    private String age;
    private String faith;
    private String hair;
    private String skin;
    private String eyes;
    private String height;
    private String weight;
    private String gender;
    private AlignmentEnum alignment;
    private Map<Ability, Integer> abilities;
    // Index 0 is the first class.
    private List<ClassEntryDraftDTO> classes;
    private Long speciesId;
    private SizeEnum size;
    // Character creation B1 (P6): null leaves the stored picks alone, [] clears them.
    private List<PickDraftDTO> picks;
    // B2b: null leaves the stored feats alone.
    private List<FeatDraftDTO> feats;
    // B3a: the client sends spell picks (spellIds) and picked spellcasting
    // abilities. Absent = false, a client built before them: the stored picks
    // of those kinds are not removed because the draft does not name them.
    private boolean spellPicks;
    // Part C2 P1: null leaves the link, the text, the replacements and the
    // items alone (older clients); a backgroundId of null means no background.
    private BackgroundDraftDTO background;
}
