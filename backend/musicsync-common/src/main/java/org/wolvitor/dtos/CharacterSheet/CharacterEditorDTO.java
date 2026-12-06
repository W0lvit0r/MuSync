package org.wolvitor.dtos.CharacterSheet;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AlignmentEnum;
import org.wolvitor.enums.SizeEnum;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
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
    // Linked entries only: first class first, then by entry id. B3b: each
    // carries its stored chosen spells (spellIds, never null here).
    private List<ClassEntryDraftDTO> classes;
    private Long speciesId;
    private SizeEnum size;
    private List<ImportAdjustmentRowDTO> adjustments;
    // Imported entries with no linked class; shown read-only.
    private List<String> unlinkedClassNames;
    // B1: the stored picks, one entry per choice feature in pick order.
    private List<PickDraftDTO> picks = new ArrayList<>();
    // B1 P3: skills the stored character is proficient in (stored level or feat).
    private List<Long> proficientSkillIds = new ArrayList<>();
    // B2a D10: created by the PDF import; its stored scores are the PDF's final ones.
    private boolean imported;
    // B2a P7: the "+1" picks of the character's linked feats, one row per increase.
    private List<FeatScoreIncreaseDTO> featScoreIncreases = new ArrayList<>();
    // B2b: every stored feat row in position order, attached or not.
    private List<EditorFeatDTO> feats = new ArrayList<>();
    // B2b P2: the stored proficiency sets, for the client's prerequisite mirror.
    private StoredProficienciesDTO storedProficiencies = new StoredProficienciesDTO();
    // B2b P2: a class entry carries imported spellcasting rows.
    private boolean importedSpellcasting;
    // B2b (prerequisite mirror): the sum of the levels of the class entries
    // without a linked class; they count for "level N+".
    private int unlinkedClassLevels;
    // B2b (prerequisite mirror): per score, the sum of the player's own BONUS
    // rows on its slot (not the "Imported adjustment" rows); abilities with 0
    // are left out.
    private Map<Ability, Integer> manualScoreBonuses = new EnumMap<>(Ability.class);
    // B3b P5: class id -> the ability that class entry casts with, for the
    // linked entries that have one (an imported spellcasting row wins over
    // the subclass's and the class's ability).
    private Map<Long, Ability> spellcastingAbilities = new LinkedHashMap<>();
    // B3b: the chosen spells the editor does not manage but that still count
    // as "already chosen" (T8): spell id -> the name of the unlinked class
    // entry the stored switched-on row sits on, "" for a row without a class.
    private Map<Long, String> spellsChosenElsewhere = new LinkedHashMap<>();
    // Part C2: the linked background and its replacements; backgroundId is null
    // without a link (a PDF background is only text). equipmentItemIds stays
    // empty: the client computes the duplicates and the rows from the draft.
    private BackgroundDraftDTO background = new BackgroundDraftDTO();
    // Part C2: the stored background text (the PDF's, or the linked background's
    // name); read-only in the editor, shown while nothing is linked.
    private String backgroundText;
    // The backgrounds the character has received gold from (sorted ids):
    // switching back to one of them adds its items but no gold.
    private List<Long> backgroundsWithGold = new ArrayList<>();
}
