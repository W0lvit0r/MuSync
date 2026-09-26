import { CharacterFeatDTO, CharacterFeatPickDTO } from "@/types/FeatsTypes";

export const MISSING_PICK = "— (pick missing)";

// A MISSING row (backend A9) or, defensively, a null value is a missing pick.
// Everything else is printed as sent; abilities arrive as "CON".
export function featPickText(pick: CharacterFeatPickDTO): string {
  return pick.valueType === "MISSING" || pick.value === null ? MISSING_PICK : pick.value;
}

// Picks arrive in tree order (D18). Consecutive picks of one Selection (same
// selectionId) share a group ("Fire Bolt, Light"); groups are joined with " · ".
export function featPicksText(picks: CharacterFeatPickDTO[]): string {
  const groups: string[][] = [];
  let lastSelectionId: number | null = null;
  for (const pick of picks) {
    const text = featPickText(pick);
    if (groups.length > 0 && pick.selectionId === lastSelectionId) {
      groups[groups.length - 1].push(text);
    } else {
      groups.push([text]);
    }
    lastSelectionId = pick.selectionId;
  }
  return groups.map((group) => group.join(", ")).join(" · ");
}

// D21: a linked feat shows its current name, so a rename propagates; an
// unlinked one shows the raw PDF name.
export function featDisplayName(feat: CharacterFeatDTO): string {
  return feat.linked && feat.linkedFeatName ? feat.linkedFeatName : feat.featName;
}
