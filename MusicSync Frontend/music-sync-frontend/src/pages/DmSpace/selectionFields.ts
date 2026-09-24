import { AbilityPurpose, FeatureDTO, FeatureRequestDTO, MainAbility, SelectionType } from "@/types/ClassesTypes";

// The editable Selection fields of a feat's CHOICE (D7), all types at once so
// switching the type in the create modal keeps what was typed.
export interface SelectionFieldsValue {
  selectionType: SelectionType;
  abilities: MainAbility[];
  abilityPurpose: AbilityPurpose;
  allowRepeat: boolean;
  spellLevel: number;
  spellClassId: number | null;
}

export function defaultSelectionFields(): SelectionFieldsValue {
  return {
    selectionType: "OPTIONS",
    abilities: [],
    abilityPurpose: "SCORE_INCREASE",
    allowRepeat: false,
    spellLevel: 0,
    spellClassId: null,
  };
}

export function selectionFieldsOf(feature: FeatureDTO): SelectionFieldsValue {
  const defaults = defaultSelectionFields();
  return {
    selectionType: feature.selectionType ?? defaults.selectionType,
    abilities: feature.abilities ?? defaults.abilities,
    abilityPurpose: feature.abilityPurpose ?? defaults.abilityPurpose,
    allowRepeat: feature.allowRepeat ?? defaults.allowRepeat,
    spellLevel: feature.spellLevel ?? defaults.spellLevel,
    spellClassId: feature.spellClassId ?? defaults.spellClassId,
  };
}

export type SelectionRequestFields = Pick<
  FeatureRequestDTO,
  "selectionType" | "abilities" | "abilityPurpose" | "allowRepeat" | "spellLevel" | "spellClassId"
>;

// Only the chosen type's fields; the others are omitted, not sent as null.
export function selectionRequestFields(value: SelectionFieldsValue): SelectionRequestFields {
  switch (value.selectionType) {
    case "OPTIONS":
      return { selectionType: "OPTIONS" };
    case "ABILITY":
      return {
        selectionType: "ABILITY",
        abilities: value.abilities,
        abilityPurpose: value.abilityPurpose,
        allowRepeat: value.allowRepeat,
      };
    case "SPELLS":
      return { selectionType: "SPELLS", spellLevel: value.spellLevel, spellClassId: value.spellClassId };
  }
}

// D7/D8, checked before the call. The server stays authoritative.
// Controller ruling 1: the backend also rejects an allowRepeat ABILITY
// Selection whose picks exceed 2x the number of allowed abilities.
export function validateSelection(value: SelectionFieldsValue, picks: number): string | null {
  if (value.selectionType === "ABILITY") {
    const n = value.abilities.length;
    const noun = `abilit${n === 1 ? "y" : "ies"}`;
    if (n === 0) return "Pick at least one ability.";
    if (!value.allowRepeat && picks > n) {
      return `Picks can't exceed the ${n} allowed ${noun} unless the same ability may be picked twice.`;
    }
    if (value.allowRepeat && picks > 2 * n) {
      return `Picks can't exceed twice the ${n} allowed ${noun} (${2 * n}) even with repeats allowed.`;
    }
  }
  if (value.selectionType === "SPELLS") {
    const level = value.spellLevel;
    if (!Number.isInteger(level) || level < 0 || level > 9) return "The spell level must be between 0 and 9.";
  }
  return null;
}
