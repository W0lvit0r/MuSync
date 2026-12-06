import type { BackgroundItemDTO } from "@/types/BackgroundsTypes";
import type { Ability, AlignmentEnum, Die, SizeEnum } from "@/types/CharacterSheetTypes";
import type { FeatureDTO } from "@/types/ClassesTypes";
import type { FeatPrerequisiteDTO } from "@/types/FeatsTypes";
import type { SpellSchool } from "@/types/SpellsTypes";

// Mirrors the Java DTOs in org.wolvitor.dtos.CharacterSheet (Character Creation, Parts A, B1, B2a, B2b, B3a and B3b).

export type DraftTab = "GENERAL" | "CLASS" | "SPECIES" | "ABILITIES" | "FEATS" | "SPELLS" | "BACKGROUND";

// Index 0 of CharacterDraft.classes is the first class.
export interface ClassEntryDraft {
  classId: number;
  level: number;
  subclassId: number | null;
  // B3b: the spells chosen through this class (cantrips and known or prepared
  // spells, one list). In a save, an absent key leaves the entry's stored
  // spells alone (T13) and [] removes them all; the editor data always
  // carries the entry's stored chosen spells.
  spellIds?: number[] | null;
}

// B1: the picks a draft makes for one choice feature, each list in pick order.
export interface PickDraft {
  featureId: number;
  optionIds: number[];
  values: string[];
  skillIds: number[];
  // B2a P5: ordered, repeats allowed (+2 is the same ability twice).
  abilities: Ability[];
  // B3a: the spells picked in a spell choice. The server replaces the stored
  // picks with the sent ones, so an untouched choice sends its stored ids.
  spellIds: number[];
}

// B2b: one feat of the draft.
export interface FeatDraft {
  // The stored row; null = a new feat.
  id: number | null;
  // Null only for a kept PDF row without a catalogue feat (P10).
  featId: number | null;
  // The FEAT choice the feat fills; null = not attached.
  choiceFeatureId: number | null;
  // The feat's own picks (P7, B3a P6): options, "+1" abilities,
  // proficiencies, spells and a spellcasting ability picked among several.
  picks: PickDraft[];
}

export interface CharacterDraft {
  name: string;
  age: string;
  faith: string;
  hair: string;
  skin: string;
  eyes: string;
  height: string;
  weight: string;
  gender: string;
  alignment: AlignmentEnum | null;
  abilities: Record<Ability, number | null>;
  classes: ClassEntryDraft[];
  speciesId: number | null;
  size: SizeEnum | null;
  // B1 (P6): the client always sends an array; [] clears the stored picks.
  picks: PickDraft[];
  // B2b: the client always sends an array; [] removes every stored feat.
  feats: FeatDraft[];
  // C2 P1: null = no background. A save always sends the object (with
  // backgroundId null for none); an absent key is only for older clients.
  background: BackgroundDraft | null;
}

// C2 P4: a proficiency taken in place of a background proficiency the
// character already has; exactly one replaced and one replacement, of the
// same kind (skill or tool). Mirrors BackgroundReplacementDTO.
export interface BackgroundReplacement {
  replacedSkillId: number | null;
  replacedTool: string | null;
  replacementSkillId: number | null;
  replacementTool: string | null;
}

// C2 P1/P3: the editor's background. equipmentItemIds has one entry per
// equipment row, in row order, naming the item chosen (null = none chosen);
// the server reads it only on the Finish that grants items. The editor data
// carries it empty. Mirrors BackgroundDraftDTO.
export interface BackgroundDraft {
  backgroundId: number | null;
  replacements: BackgroundReplacement[];
  equipmentItemIds: (number | null)[];
}

// The body of a save (CharacterDraftDTO). B3a: `spellPicks` tells the server
// this client sends spell picks and picked spellcasting abilities, so the
// sent picks replace the stored ones of those kinds too; a client without it
// never deletes them by leaving them out.
export interface CharacterDraftRequest extends CharacterDraft {
  spellPicks: true;
}

// field is e.g. "name", "classes[1].level", "abilities.STR", "picks[12]"
// (the choice feature's id), "feats[0]", "feats[0].picks[12]",
// "classes[1].spells[87]" (the spell's id), "classes[1].spells" (B3b P6).
// C2: "background.backgroundId", "background.replacements[0]",
// "background.equipment[1]", "background.equipment".
export interface DraftFieldError {
  tab: DraftTab;
  field: string;
  message: string;
}

// B3b P4: one class level of a casting class's (or casting subclass's) spell
// numbers. cantrips/spells are null when unknown; spells is also null for a
// class that computes its count (PreparedFormula other than NONE).
export interface CatalogSpellLimit {
  level: number;
  cantrips: number | null;
  spells: number | null;
  maxSpellLevel: number;
}

// B3b P4: how a class computes its prepared spells -- ability modifier plus
// the level, half the level rounded down, or half the level rounded up.
export type PreparedFormula = "NONE" | "LEVEL" | "HALF_DOWN" | "HALF_UP";

export interface CatalogSubclass {
  id: number;
  name: string;
  homebrew: boolean;
  features: FeatureDTO[];
  // B2b P3: the caster progression is set and not NONE.
  spellcaster: boolean;
  // B3b P4: the 20 rows the server enforces for the class with this subclass
  // (per level its own number, else the class's; all with highest level 0
  // for an explicit "no casting"). Empty when it has neither a progression
  // nor a row of its own: the class's rows apply. Not tied to `spellcaster`.
  spellLimits: CatalogSpellLimit[];
  // Its class's formula.
  preparedFormula: PreparedFormula;
  spellcastingAbility: Ability | null;
  // P1: the class whose spell list the subclass uses; null = its class's.
  spellListClassId: number | null;
}

export interface CatalogClass {
  id: number;
  name: string;
  homebrew: boolean;
  hitDie: Die | null;
  subclassChoiceLevel: number | null;
  features: FeatureDTO[];
  subclasses: CatalogSubclass[];
  // On a global class: the id of this campaign's homebrew class that
  // replaces it (amended P2); such a class is not offered for new picks.
  replacedById: number | null;
  // B2b P3: the caster progression is set and not NONE.
  spellcaster: boolean;
  // B3b P4: 20 rows (level 1..20) when the class casts on its own, else empty.
  spellLimits: CatalogSpellLimit[];
  preparedFormula: PreparedFormula;
  // The class's own spellcasting ability (an imported row's override is not here).
  spellcastingAbility: Ability | null;
}

export interface CatalogSpecies {
  id: number;
  name: string;
  homebrew: boolean;
  parentId: number | null;
  // True for a leaf (no subspecies); parents are not pickable.
  selectable: boolean;
  sizes: SizeEnum[];
  features: FeatureDTO[];
  // B2b P3: the species has at least one spellcasting ability.
  spellcaster: boolean;
}

// A standard skill the editor can offer in a skill choice.
export interface CatalogSkill {
  id: number;
  name: string;
}

// B2b: a feat the campaign can see.
export interface CatalogFeat {
  id: number;
  name: string;
  homebrew: boolean;
  description: string;
  repeatable: boolean;
  prerequisites: FeatPrerequisiteDTO[];
  features: FeatureDTO[];
}

// B3a: a spell the editor can offer in a spell choice (the member spell
// list). classIds are the classes whose list holds the spell in this campaign
// (P2: seeded lists, the DM's lists, and the campaign's homebrew classes
// replacing one of those).
export interface CatalogSpell {
  id: number;
  name: string;
  level: number;
  school: SpellSchool;
  ritual: boolean;
  attackRoll: boolean;
  homebrew: boolean;
  // B3b: the spell needs concentration.
  concentration: boolean;
  classIds: number[];
}

// C2: one starting-equipment row of a background: one item is fixed, several
// are a choice of one. Rows have no stable id; a draft's equipmentItemIds
// follow the row order.
export interface CatalogBackgroundEquipment {
  quantity: number;
  label: string | null;
  items: BackgroundItemDTO[];
}

// C2: a background the campaign can see (globals, then its homebrew).
// features are the parts (level 1).
export interface CatalogBackground {
  id: number;
  name: string;
  homebrew: boolean;
  description: string | null;
  // Gold pieces.
  gold: number;
  features: FeatureDTO[];
  equipment: CatalogBackgroundEquipment[];
}

export interface CharacterCatalog {
  classes: CatalogClass[];
  species: CatalogSpecies[];
  // B1 P2: the standard skills, by name.
  skills: CatalogSkill[];
  // B2b: the feats the campaign can see (globals, then its homebrew).
  feats: CatalogFeat[];
  // C2: the backgrounds the campaign can see (globals, then its homebrew).
  backgrounds: CatalogBackground[];
}

export type AdjustmentKind = "VALUE" | "SAVE" | "SKILL" | "SPEED" | "SENSE";

export interface ImportAdjustmentRow {
  kind: AdjustmentKind;
  id: number;
  target: string;
  value: number;
}

// B2a P7: one score increase a character's feat gives through a "+1" pick.
export interface FeatScoreIncrease {
  featName: string;
  ability: Ability;
  amount: number;
}

// B2b: a stored feat row as the editor loads it.
export interface EditorFeat extends FeatDraft {
  // The stored row (always set here).
  id: number;
  // The row's name (the PDF text for an imported feat).
  featName: string;
  // F5: the prerequisites the character no longer meets, as text.
  unmetPrerequisites: string[];
}

// B2b P2: the stored proficiency sets (enum constant names).
export interface StoredProficiencies {
  armor: string[];
  weapons: string[];
  tools: string[];
}

export interface CharacterEditorData extends CharacterDraft {
  id: number;
  campaignId: number;
  ownerId: number;
  adjustments: ImportAdjustmentRow[];
  unlinkedClassNames: string[];
  // B1 P3: skills the stored character is proficient in (stored level or feat).
  proficientSkillIds: number[];
  // B2a D10: created by the PDF import; its stored scores are the PDF's final ones.
  imported: boolean;
  // B2a P7: the "+1" picks of the character's linked feats, one row per increase.
  featScoreIncreases: FeatScoreIncrease[];
  // B2b: every stored feat row in position order, attached or not.
  feats: EditorFeat[];
  // B2b P2: the stored proficiency sets, for the prerequisite mirror.
  storedProficiencies: StoredProficiencies;
  // B2b P2: a class entry carries imported spellcasting rows.
  importedSpellcasting: boolean;
  // B2b: the sum of the levels of the class entries without a linked class.
  unlinkedClassLevels: number;
  // B2b: per score, the sum of the player's own BONUS rows on its slot
  // (abilities with 0 are left out).
  manualScoreBonuses: Partial<Record<Ability, number>>;
  // B3b P5: class id -> the ability that class entry casts with, for the
  // linked entries that have one (an imported spellcasting row wins).
  spellcastingAbilities: Record<number, Ability>;
  // B3b: the chosen spells the editor does not manage but that still count
  // as "already chosen" (T8): spell id -> the name of the unlinked class
  // entry they sit on, "" for one without a class.
  spellsChosenElsewhere: Record<number, string>;
  // C2: the linked background and its replacements (backgroundId null without
  // a link: a PDF background is only text); equipmentItemIds is empty.
  background: BackgroundDraft;
  // C2: the stored background text (the PDF's, or the linked background's
  // name); shown while nothing is linked. Optional for older payloads.
  backgroundText?: string | null;
  // The backgrounds the character has received gold from: switching back to
  // one adds its items but no gold. Optional for older payloads.
  backgroundsWithGold?: number[];
}

export const ALIGNMENTS: AlignmentEnum[] = [
  "LAWFUL_GOOD", "NEUTRAL_GOOD", "CHAOTIC_GOOD",
  "LAWFUL_NEUTRAL", "TRUE_NEUTRAL", "CHAOTIC_NEUTRAL",
  "LAWFUL_EVIL", "NEUTRAL_EVIL", "CHAOTIC_EVIL",
];
