import type { Ability, AlignmentEnum, Die, SizeEnum } from "@/types/CharacterSheetTypes";
import type { FeatureDTO } from "@/types/ClassesTypes";

// Mirrors the Java DTOs in org.wolvitor.dtos.CharacterSheet (Character Creation, Part A).

export type DraftTab = "GENERAL" | "CLASS" | "SPECIES" | "ABILITIES" | "BACKGROUND";

// Index 0 of CharacterDraft.classes is the first class.
export interface ClassEntryDraft {
  classId: number;
  level: number;
  subclassId: number | null;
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
}

// field is e.g. "name", "classes[1].level", "abilities.STR".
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

export interface CharacterCatalog {
  classes: CatalogClass[];
  species: CatalogSpecies[];
}

export type AdjustmentKind = "VALUE" | "SAVE" | "SKILL" | "SPEED" | "SENSE";

export interface ImportAdjustmentRow {
  kind: AdjustmentKind;
  id: number;
  target: string;
  value: number;
}

export interface CharacterEditorData extends CharacterDraft {
  id: number;
  campaignId: number;
  ownerId: number;
  adjustments: ImportAdjustmentRow[];
  unlinkedClassNames: string[];
}

export const ALIGNMENTS: AlignmentEnum[] = [
  "LAWFUL_GOOD", "NEUTRAL_GOOD", "CHAOTIC_GOOD",
  "LAWFUL_NEUTRAL", "TRUE_NEUTRAL", "CHAOTIC_NEUTRAL",
  "LAWFUL_EVIL", "NEUTRAL_EVIL", "CHAOTIC_EVIL",
];
