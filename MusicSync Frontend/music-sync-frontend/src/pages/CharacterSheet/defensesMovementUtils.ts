import { SenseEntryDTO, SpeedEntryDTO, SpeedType } from "@/types/CharacterSheetTypes";

// DefenseTypes/Defendables arrive as SCREAMING_SNAKE (e.g. "MAGICAL_SLEEP") --
// this renders them as "Magical Sleep" for display. SpeedType values are the
// same shape, so movement labels go through it too.
export function formatEnumLabel(value: string): string {
  return value
    .split("_")
    .map((word) => word.charAt(0) + word.slice(1).toLowerCase())
    .join(" ");
}

// Per MUSYNC-105's AC the panel lists movement in a fixed order. speeds[] is
// sparse and the backend doesn't promise an ordering, so sort into that same
// order here rather than rendering whatever order the response happened to use.
const SPEED_ORDER: SpeedType[] = ["WALKING", "CLIMBING", "SWIMMING", "FLYING", "BURROWING"];

export function orderSpeeds(speeds: SpeedEntryDTO[]): SpeedEntryDTO[] {
  return [...speeds].sort(
    (a, b) => SPEED_ORDER.indexOf(a.type) - SPEED_ORDER.indexOf(b.type),
  );
}

const SENSE_ORDER: SenseEntryDTO["type"][] = ["DARKVISION", "BLINDSIGHT", "TREMORSENSE", "TRUESIGHT"];

export function orderSenses(senses: SenseEntryDTO[]): SenseEntryDTO[] {
  return [...senses].sort(
    (a, b) => SENSE_ORDER.indexOf(a.type) - SENSE_ORDER.indexOf(b.type),
  );
}
