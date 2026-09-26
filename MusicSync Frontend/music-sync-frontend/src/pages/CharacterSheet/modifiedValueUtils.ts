import { ModifiedValueDTO } from "@/types/CharacterSheetTypes";
import { formatModifier } from "./abilitiesSavingThrowsUtils";

// A calculated field is null when the underlying value was never imported for
// this character -- distinct from an imported zero, which is a real value.
export const MISSING_VALUE = "—";

export function modifiedValue(modified: ModifiedValueDTO | null): number | null {
  return modified === null ? null : modified.value;
}

// Signed, for anything read as a D&D modifier (saving throws, skills,
// initiative). A never-imported field shows the placeholder rather than a
// made-up "+0", which would be indistinguishable from a real zero.
export function formatOptionalModifier(modified: ModifiedValueDTO | null): string {
  const value = modifiedValue(modified);
  return value === null ? MISSING_VALUE : formatModifier(value);
}

// Unsigned, for anything read as a plain score (ability scores, armor class).
export function formatOptionalValue(modified: ModifiedValueDTO | null): string {
  const value = modifiedValue(modified);
  return value === null ? MISSING_VALUE : `${value}`;
}
