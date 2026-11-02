import { FeatureDTO } from "@/types/ClassesTypes";

// Part C1. Mirrors the Java DTOs in dtos/Backgrounds.

// One catalogue item an equipment row offers.
export interface BackgroundItemDTO {
  id: number;
  name: string;
}

// One starting-equipment row: one item is fixed, several are a choice of one.
// The id is not stable (a PUT replaces the whole list, so every row gets a new
// one) and may be null right after a save: never use it as a key or store it.
export interface BackgroundEquipmentDTO {
  id: number | null;
  quantity: number;
  label: string | null;
  items: BackgroundItemDTO[];
}

// GET /{campaignId}/backgrounds/{id} and every background mutation. global =
// SRD, read-only. gold is gold pieces only. features holds the parts, which
// have no level (stored as 1).
export interface BackgroundDTO {
  id: number;
  campaignId: number | null;
  global: boolean;
  name: string;
  description: string | null;
  gold: number;
  features: FeatureDTO[];
  equipment: BackgroundEquipmentDTO[];
}

// What the list needs from GET /{campaignId}/backgrounds.
export type BackgroundSummaryDTO = Pick<BackgroundDTO, "id" | "name" | "global">;

// One equipment row of POST and PUT. A missing quantity means 1; itemIds needs
// at least one item, several make a choice of one.
export interface BackgroundEquipmentRequestDTO {
  quantity: number;
  label: string | null;
  itemIds: number[];
}

// POST and PUT. PUT is a full replace: gold and equipment are required ([] for none).
export interface BackgroundRequestDTO {
  name: string;
  description: string | null;
  gold: number;
  equipment: BackgroundEquipmentRequestDTO[];
}

export function isReadOnlyBackground(b: Pick<BackgroundDTO, "global">): boolean {
  return b.global;
}

export function toBackgroundSummary(b: BackgroundDTO): BackgroundSummaryDTO {
  return { id: b.id, name: b.name, global: b.global };
}
