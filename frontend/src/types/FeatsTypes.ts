import { FeatureDTO, MainAbility } from "@/types/ClassesTypes";

// Feats D9. All prerequisites of a feat must hold.
export type PrerequisiteType = "MIN_LEVEL" | "MIN_ABILITY" | "SPELLCASTING" | "PROFICIENCY" | "FEAT" | "TEXT";
export type ProficiencyCategory = "ARMOR" | "WEAPON" | "TOOL" | "SKILL" | "LANGUAGE";

export const PREREQUISITE_TYPES: PrerequisiteType[] = [
  "MIN_LEVEL", "MIN_ABILITY", "SPELLCASTING", "PROFICIENCY", "FEAT", "TEXT",
];
export const PREREQUISITE_TYPE_LABELS: Record<PrerequisiteType, string> = {
  MIN_LEVEL: "Minimum level",
  MIN_ABILITY: "Minimum ability score",
  SPELLCASTING: "Spellcasting",
  PROFICIENCY: "Proficiency",
  FEAT: "Other feat",
  TEXT: "Text",
};
export const PROFICIENCY_CATEGORIES: ProficiencyCategory[] = ["ARMOR", "WEAPON", "TOOL", "SKILL", "LANGUAGE"];
export const PROFICIENCY_CATEGORY_LABELS: Record<ProficiencyCategory, string> = {
  ARMOR: "Armor",
  WEAPON: "Weapon",
  TOOL: "Tool",
  SKILL: "Skill",
  LANGUAGE: "Language",
};
// Feat prerequisites keep offering only ARMOR/WEAPON/TOOL (backend restriction).
// Proficiency Selections use the full list.
export const PREREQUISITE_PROFICIENCY_CATEGORIES: ProficiencyCategory[] = ["ARMOR", "WEAPON", "TOOL"];

// One prerequisite row, the same shape both ways. The columns a type doesn't
// use are null or []: MIN_LEVEL uses value; MIN_ABILITY value + abilities
// ("STR or DEX 13+" is one row); PROFICIENCY the category + an enum
// constant; FEAT requiredFeatId; TEXT text; SPELLCASTING nothing.
export interface FeatPrerequisiteDTO {
  type: PrerequisiteType;
  value: number | null;
  abilities: MainAbility[];
  proficiencyCategory: ProficiencyCategory | null;
  proficiencyValue: string | null;
  requiredFeatId: number | null;
  text: string | null;
  // Response-only: the required feat's current name, so a rename shows and
  // an off-list feat (e.g. deleted) can still be labelled. toPrerequisiteRequest
  // never sends it back.
  requiredFeatName?: string | null;
}

// GET /{campaignId}/feats/{featId} and every feat mutation. global = SRD,
// read-only (D2). features holds the feat's parts (D4).
export interface FeatDTO {
  id: number;
  campaignId: number | null;
  global: boolean;
  name: string;
  description: string | null;
  repeatable: boolean;
  prerequisites: FeatPrerequisiteDTO[];
  features: FeatureDTO[];
}

// What the list needs from GET /{campaignId}/feats.
export type FeatSummaryDTO = Pick<FeatDTO, "id" | "name" | "global" | "repeatable">;

// POST and PUT. PUT requires prerequisites and replaces the list (D22).
export interface FeatRequestDTO {
  name: string;
  description: string | null;
  repeatable: boolean;
  prerequisites: FeatPrerequisiteDTO[];
}

// A class a SPELLS Selection can filter by (D7).
export interface SelectionClassOption {
  id: number;
  name: string;
}

// Passed as `featMode` to the shared feature-tree components.
export interface FeatTreeContext {
  classes: SelectionClassOption[];
}

export function isReadOnlyFeat(f: Pick<FeatDTO, "global">): boolean {
  return f.global;
}

export function toFeatSummary(f: FeatDTO): FeatSummaryDTO {
  return { id: f.id, name: f.name, global: f.global, repeatable: f.repeatable };
}

// Toggles an item, keeping the canonical order of `all`.
export function toggleInOrder<T>(all: T[], selected: T[], item: T): T[] {
  const next = selected.includes(item) ? selected.filter((s) => s !== item) : [...selected, item];
  return all.filter((a) => next.includes(a));
}

// Feats D18 + backend A9: the character payload's read-only feats list.
// picks come in tree order. A Selection short of its count has one MISSING
// row (value null) per missing pick. An OPTION or SPELL value is a name; an
// ABILITY value is the enum name ("CON"). A PROFICIENCY value (B2b) is the
// skill's or the constant's display name.
export type FeatPickValueType = "OPTION" | "ABILITY" | "SPELL" | "PROFICIENCY" | "MISSING";

export interface CharacterFeatPickDTO {
  selectionId: number;
  selectionName: string;
  value: string | null;
  valueType: FeatPickValueType;
}

export interface CharacterFeatDTO {
  id: number;
  // The raw name from the PDF (D10).
  featName: string;
  featId: number | null;
  // The linked feat's current name, so a rename shows (D21); null when unlinked.
  linkedFeatName: string | null;
  linked: boolean;
  picks: CharacterFeatPickDTO[];
}
