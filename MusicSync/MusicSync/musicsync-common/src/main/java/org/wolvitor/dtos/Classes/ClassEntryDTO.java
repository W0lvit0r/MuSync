package org.wolvitor.dtos.Classes;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// One row of GET /{campaignId}/class-entries (class-model-merge Task 5):
// one character's class entry (character_classes row), for the DM to
// reassign to a class. className is the same display resolution as
// Class.displayName() -- the linked class's name, or the raw imported name
// when nothing is linked yet -- so the DM sees what the player's sheet
// shows, not just the linkage state.
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ClassEntryDTO {
    private Long entryId;
    private Long characterId;
    private String characterName;
    private String entryName;
    private Integer level;
    private Long classId;
    private String className;
    // D12/D16: the linked subclass (null when none), the subclass text
    // exactly as the PDF named it, and the linked subclass's own name --
    // kept apart so the DM sees both when they differ.
    private Long subclassId;
    private String subclassName;
    private String linkedSubclassName;
}
