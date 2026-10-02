package org.wolvitor.dtos.CharacterSheet;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AlignmentEnum;
import org.wolvitor.enums.SizeEnum;

import java.util.List;
import java.util.Map;

// What the character editor prefills from: the draft fields as stored (base
// scores, never derived values) plus the import adjustments and the imported
// class entries that could not be linked to a class.
@Getter
@Setter
@NoArgsConstructor
public class CharacterEditorDTO {
    private Long id;
    private Long campaignId;
    private Long ownerId;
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
    // Stored base scores; a value is null when unknown.
    private Map<Ability, Integer> abilities;
    // Linked entries only: first class first, then by entry id.
    private List<ClassEntryDraftDTO> classes;
    private Long speciesId;
    private SizeEnum size;
    private List<ImportAdjustmentRowDTO> adjustments;
    // Imported entries with no linked class; shown read-only.
    private List<String> unlinkedClassNames;
}
