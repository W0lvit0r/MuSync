import type { Ability, AlignmentEnum, Die, SizeEnum } from "@/types/CharacterSheetTypes";
import type { FeatureDTO } from "@/types/ClassesTypes";

// Mirrors the Java DTOs in org.wolvitor.dtos.CharacterSheet (Character Creation, Parts A, B1 and B2a).

export type DraftTab = "GENERAL" | "CLASS" | "SPECIES" | "ABILITIES" | "BACKGROUND";

// Index 0 of CharacterDraft.classes is the first class.
export interface ClassEntryDraft {
  classId: number;
  level: number;
  subclassId: number | null;
}

// B1: the picks a draft makes for one choice feature, each list in pick order.
export interface PickDraft {
  featureId: number;
  optionIds: number[];
  values: string[];
  skillIds: number[];
  // B2a P5: ordered, repeats allowed (+2 is the same ability twice).
  abilities: Ability[];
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
}

// field is e.g. "name", "classes[1].level", "abilities.STR", "picks[12]"
// (the choice feature's id).
export interface DraftFieldError {
  tab: Exclude<DraftTab, "BACKGROUND">;
  field: string;
  message: string;
}

export interface CatalogSubclass {
  id: number;
  name: string;
  homebrew: boolean;
  features: FeatureDTO[];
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
}

// A standard skill the editor can offer in a skill choice.
export interface CatalogSkill {
  id: number;
  name: string;
}

export interface CharacterCatalog {
  classes: CatalogClass[];
  species: CatalogSpecies[];
  // B1 P2: the standard skills, by name.
  skills: CatalogSkill[];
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
}

export const ALIGNMENTS: AlignmentEnum[] = [
  "LAWFUL_GOOD", "NEUTRAL_GOOD", "CHAOTIC_GOOD",
  "LAWFUL_NEUTRAL", "TRUE_NEUTRAL", "CHAOTIC_NEUTRAL",
  "LAWFUL_EVIL", "NEUTRAL_EVIL", "CHAOTIC_EVIL",
];
