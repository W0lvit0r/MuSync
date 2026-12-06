// MUSYNC-251. A character's proficiencies arrive as enum constants
// (HEAVY_ARMOR); the readable names come separately from MUSYNC-250's
// /proficiencies/labels endpoint.

// Last-resort rendering for a constant the labels response doesn't know --
// an enum that grew ahead of this client, or labels that failed to load.
// It cannot restore punctuation ("Crossbow, Light" comes back as "Crossbow
// Light"), which is exactly why the backend owns the real names; this only
// has to beat showing the player a raw CROSSBOW_LIGHT.
function prettifyConstant(constant: string): string {
  return constant
    .split("_")
    .filter((word) => word.length > 0)
    .map((word) => word.charAt(0).toUpperCase() + word.slice(1).toLowerCase())
    .join(" ");
}

export function proficiencyLabel(
  constant: string,
  labels: Record<string, string> | undefined,
): string {
  return labels?.[constant] ?? prettifyConstant(constant);
}

// The backend fields are Sets, so the order they arrive in is arbitrary and
// can differ between loads. Sorting by the displayed name (not the
// constant) keeps the window stable and alphabetical as the player reads it
// -- MARTIAL_WEAPONS sorts under "M", not between LANCE and MAUL.
export function sortedProficiencyLabels(
  values: string[],
  labels: Record<string, string> | undefined,
): string[] {
  return values
    .map((constant) => proficiencyLabel(constant, labels))
    .sort((a, b) => a.localeCompare(b));
}
