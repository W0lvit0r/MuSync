import {
  ABILITY_PURPOSE_LABELS,
  AbilityPurpose,
  FeatureDTO,
  FeatureRequestDTO,
  MainAbility,
  SelectionType,
} from "@/types/ClassesTypes";
import { PROFICIENCY_CATEGORY_LABELS, ProficiencyCategory } from "@/types/FeatsTypes";
import type { SelectionClassOption } from "@/types/FeatsTypes";

// The editable Selection fields of a feat's CHOICE (D7), all types at once so
// switching the type in the create modal keeps what was typed.
export interface SelectionFieldsValue {
  selectionType: SelectionType;
  abilities: MainAbility[];
  abilityPurpose: AbilityPurpose;
  allowRepeat: boolean;
  spellLevel: number;
  spellClassId: number | null;
  proficiencyCategory: ProficiencyCategory | null;
}

export function defaultSelectionFields(): SelectionFieldsValue {
  return {
    selectionType: "OPTIONS",
    abilities: [],
    abilityPurpose: "SCORE_INCREASE",
    allowRepeat: false,
    spellLevel: 0,
    spellClassId: null,
    proficiencyCategory: null,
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
    proficiencyCategory: feature.proficiencyCategory ?? defaults.proficiencyCategory,
  };
}

export type SelectionRequestFields = Pick<
  FeatureRequestDTO,
  | "selectionType"
  | "abilities"
  | "abilityPurpose"
  | "allowRepeat"
  | "spellLevel"
  | "spellClassId"
  | "proficiencyCategory"
>;

// Only the chosen type's fields; the others are omitted, not sent as null.
// featMode: the E1 ruling -- the backend 400s "spellClassId is only
// supported on feats for now" -- so a non-feat SPELLS Selection never sends
// the key at all, not even as null.
export function selectionRequestFields(value: SelectionFieldsValue, featMode: boolean): SelectionRequestFields {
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
      return featMode
        ? { selectionType: "SPELLS", spellLevel: value.spellLevel, spellClassId: value.spellClassId }
        : { selectionType: "SPELLS", spellLevel: value.spellLevel };
    case "PROFICIENCY":
      return { selectionType: "PROFICIENCY", proficiencyCategory: value.proficiencyCategory };
    case "FEAT":
      return { selectionType: "FEAT" };
  }
}

// D7/D8, checked before the call. The server stays authoritative.
// Controller ruling 1: the backend also rejects an allowRepeat ABILITY
// Selection whose picks exceed 2x the number of allowed abilities.
export function validateSelection(value: SelectionFieldsValue, picks: number): string | null {
  if (!Number.isInteger(picks)) return "Picks must be a whole number.";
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
  if (value.selectionType === "PROFICIENCY" && value.proficiencyCategory === null) {
    return "a Proficiency Selection needs a proficiencyCategory";
  }
  return null;
}

// One line under a Selection's card, e.g. "Pick 2 cantrips from Wizard".
export function selectionSummary(feature: FeatureDTO, classes: SelectionClassOption[]): string {
  const picks = feature.pickCounts[0]?.picks ?? 1;
  const plural = picks === 1 ? "" : "s";
  const v = selectionFieldsOf(feature);
  switch (v.selectionType) {
    case "OPTIONS":
      return `Pick ${picks} option${plural}`;
    case "ABILITY": {
      const repeat = v.allowRepeat ? " · the same ability may be picked twice" : "";
      return `Pick ${picks} of ${v.abilities.join(", ")} · ${ABILITY_PURPOSE_LABELS[v.abilityPurpose]}${repeat}`;
    }
    case "SPELLS": {
      const what = v.spellLevel === 0 ? `cantrip${plural}` : `level-${v.spellLevel} spell${plural}`;
      const from =
        v.spellClassId === null
          ? "any class"
          : classes.find((c) => c.id === v.spellClassId)?.name ?? `class #${v.spellClassId}`;
      return `Pick ${picks} ${what} from ${from}`;
    }
    case "PROFICIENCY": {
      const noun = `proficienc${picks === 1 ? "y" : "ies"}`;
      const category = v.proficiencyCategory === null ? "" : ` · ${PROFICIENCY_CATEGORY_LABELS[v.proficiencyCategory]}`;
      return `Pick ${picks} ${noun}${category}`;
    }
    case "FEAT":
      return `Pick ${picks} feat${plural}`;
  }
}
