import {
  CharacterConditionDTO,
  ConditionDefinitionDTO,
  Conditions,
} from "@/types/CharacterSheetTypes";

// MUSYNC-257. The bucketing and the two greyed-out rules, kept out of the
// component so they can be tested without rendering -- same split as
// specialProficienciesUtils and skillPanelsUtils.

// Last-resort rendering for a condition the definitions response doesn't
// know: an enum that grew ahead of this client, or definitions that failed
// to load. Only has to beat showing the player a raw RESTRAINED.
function prettifyConstant(constant: string): string {
  return constant
    .split("_")
    .filter((word) => word.length > 0)
    .map((word) => word.charAt(0).toUpperCase() + word.slice(1).toLowerCase())
    .join(" ");
}

export function definitionsByCondition(
  definitions: ConditionDefinitionDTO[],
): Map<Conditions, ConditionDefinitionDTO> {
  return new Map(definitions.map((definition) => [definition.condition, definition]));
}

export function conditionLabel(
  condition: Conditions,
  definitions: Map<Conditions, ConditionDefinitionDTO> | undefined,
): string {
  return definitions?.get(condition)?.label ?? prettifyConstant(condition);
}

// Sorted by the DISPLAYED label rather than the enum constant: the two
// coincide today, but the AC is about what the player reads, and a label
// that stops being the prettified constant would silently break the order.
export function bucketConditions(
  rows: CharacterConditionDTO[],
  definitions: Map<Conditions, ConditionDefinitionDTO> | undefined,
): { applied: CharacterConditionDTO[]; unapplied: CharacterConditionDTO[] } {
  const byLabel = (a: CharacterConditionDTO, b: CharacterConditionDTO) =>
    conditionLabel(a.condition, definitions).localeCompare(
      conditionLabel(b.condition, definitions),
    );
  return {
    applied: rows.filter((row) => row.applied).sort(byLabel),
    unapplied: rows.filter((row) => !row.applied).sort(byLabel),
  };
}

// Immunity blocks applying and nothing else. It deliberately does NOT block
// unapplying: the backend never clears `applied` for an immune condition, so
// a manually-applied-then-made-immune row is reachable and must stay
// removable, or it would be stuck on the sheet forever.
export function canApply(row: CharacterConditionDTO): boolean {
  return !row.immune;
}

export function canUnapply(row: CharacterConditionDTO): boolean {
  return row.source !== "FEATURE";
}

// Paired with a disabled control in every case except one -- a disabled
// control with no reason is what generates support questions. Says "class
// feature", never "item or class feature": items cannot grant conditions
// (Effect attaches only to Passive, and Inventory has no Effect linkage at
// all).
//
// The one exception: an applied, MANUAL-source row the character has since
// become immune to. canUnapply is true there (immunity blocks applying,
// never removing), so this reason describes a control that stays live.
// Callers that render this string next to a control must gate it on the
// control actually being disabled -- see ConditionsModal's `showReason`.
export function disabledReason(row: CharacterConditionDTO): string | null {
  if (row.source === "FEATURE") {
    return `Granted by ${row.sourceFeatureName ?? "a class feature"}${
      row.sourceClassName ? ` (${row.sourceClassName})` : ""
    }`;
  }
  if (row.immune) {
    return row.immuneSource === "FEATURE"
      ? "Immune — from a class feature"
      : "Immune — from this character's defenses";
  }
  return null;
}
