import { Ability, SizeEnum } from "@/types/CharacterSheetTypes";
import { FeatureDTO } from "@/types/ClassesTypes";

// Mirrors the backend CreatureType enum (species D6).
export type CreatureType =
  | "ABERRATION"
  | "BEAST"
  | "CELESTIAL"
  | "CONSTRUCT"
  | "DRAGON"
  | "ELEMENTAL"
  | "FEY"
  | "FIEND"
  | "GIANT"
  | "HUMANOID"
  | "MONSTROSITY"
  | "OOZE"
  | "PLANT"
  | "UNDEAD";

export const CREATURE_TYPES: CreatureType[] = [
  "ABERRATION", "BEAST", "CELESTIAL", "CONSTRUCT", "DRAGON", "ELEMENTAL", "FEY",
  "FIEND", "GIANT", "HUMANOID", "MONSTROSITY", "OOZE", "PLANT", "UNDEAD",
];
export const SIZES: SizeEnum[] = ["TINY", "SMALL", "MEDIUM", "LARGE", "HUGE", "GARGANTUAN"];
export const ABILITIES: Ability[] = ["STR", "DEX", "CON", "INT", "WIS", "CHA"];

// GET /{campaignId}/species: top-level species, each with the subspecies
// this campaign can see. campaignId null = global (read-only). A leaf has no
// subspecies; only a leaf owns features and can be linked (D3).
export interface SpeciesDTO {
  id: number;
  campaignId: number | null;
  parentId: number | null;
  name: string;
  description: string | null;
  sizes: SizeEnum[];
  creatureType: CreatureType | null;
  spellcastingAbilities: Ability[];
  leaf: boolean;
  features: FeatureDTO[];
  subspecies: SpeciesDTO[];
}

// POST: null list/creatureType fields copy the parent's (A6).
// PUT: a full replace; sizes and spellcastingAbilities are required (A5).
export interface SpeciesRequestDTO {
  name: string;
  parentId: number | null;
  description: string | null;
  sizes: SizeEnum[] | null;
  creatureType: CreatureType | null;
  spellcastingAbilities: Ability[] | null;
}

// One character's species link. `species` is the raw imported text.
export interface SpeciesEntryDTO {
  characterId: number;
  characterName: string | null;
  species: string | null;
  speciesId: number | null;
  linkedSpeciesName: string | null;
  speciesSpellcastingAbility: Ability | null;
}

export function isReadOnlySpecies(s: Pick<SpeciesDTO, "campaignId">): boolean {
  return s.campaignId === null;
}

// Every linkable species, labelled "Parent › Child" for a subspecies.
export function leafSpecies(tree: SpeciesDTO[]): { species: SpeciesDTO; label: string }[] {
  return tree.flatMap((top) =>
    top.leaf
      ? [{ species: top, label: top.name }]
      : top.subspecies.map((sub) => ({ species: sub, label: `${top.name} › ${sub.name}` })),
  );
}
