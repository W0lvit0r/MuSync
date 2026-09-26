import { ProficiencyLabelsDTO } from "@/types/CharacterSheetTypes";
import { FeatPrerequisiteDTO, PrerequisiteType, ProficiencyCategory } from "@/types/FeatsTypes";
import { proficiencyLabel } from "@/pages/CharacterSheet/specialProficienciesUtils";

function blank(type: PrerequisiteType): FeatPrerequisiteDTO {
  return {
    type,
    value: null,
    abilities: [],
    proficiencyCategory: null,
    proficiencyValue: null,
    requiredFeatId: null,
    text: null,
  };
}

// A new row of the given type, with sensible starting values.
export function emptyPrerequisite(type: PrerequisiteType): FeatPrerequisiteDTO {
  switch (type) {
    case "MIN_LEVEL":
      return { ...blank(type), value: 4 };
    case "MIN_ABILITY":
      return { ...blank(type), value: 13 };
    case "PROFICIENCY":
      return { ...blank(type), proficiencyCategory: "ARMOR" };
    case "TEXT":
      return { ...blank(type), text: "" };
    default:
      return blank(type);
  }
}

// The request row: only the type's own columns, the rest null or [] (the
// backend checks which columns each type requires).
export function toPrerequisiteRequest(p: FeatPrerequisiteDTO): FeatPrerequisiteDTO {
  const base = blank(p.type);
  switch (p.type) {
    case "MIN_LEVEL":
      return { ...base, value: p.value };
    case "MIN_ABILITY":
      return { ...base, value: p.value, abilities: p.abilities };
    case "SPELLCASTING":
      return base;
    case "PROFICIENCY":
      return { ...base, proficiencyCategory: p.proficiencyCategory, proficiencyValue: p.proficiencyValue };
    case "FEAT":
      return { ...base, requiredFeatId: p.requiredFeatId };
    case "TEXT":
      return { ...base, text: (p.text ?? "").trim() };
  }
}

function inRange(value: number | null, min: number, max: number): boolean {
  return value !== null && Number.isInteger(value) && value >= min && value <= max;
}

// The first broken row's message, or null. The server stays authoritative.
export function validatePrerequisites(list: FeatPrerequisiteDTO[]): string | null {
  for (let i = 0; i < list.length; i++) {
    const p = list[i];
    const n = i + 1;
    switch (p.type) {
      case "MIN_LEVEL":
        if (!inRange(p.value, 1, 20)) return `Prerequisite ${n}: the level must be between 1 and 20.`;
        break;
      case "MIN_ABILITY":
        if (p.abilities.length === 0) return `Prerequisite ${n}: pick at least one ability.`;
        if (!inRange(p.value, 1, 30)) return `Prerequisite ${n}: the score must be between 1 and 30.`;
        break;
      case "PROFICIENCY":
        if (!p.proficiencyCategory || !p.proficiencyValue) return `Prerequisite ${n}: pick a proficiency.`;
        break;
      case "FEAT":
        if (p.requiredFeatId === null) return `Prerequisite ${n}: pick a feat.`;
        break;
      case "TEXT": {
        const text = (p.text ?? "").trim();
        if (!text) return `Prerequisite ${n}: the text is required.`;
        if (text.length > 500) return `Prerequisite ${n}: the text must be at most 500 characters.`;
        break;
      }
      case "SPELLCASTING":
        break;
    }
  }
  return null;
}

// The enum constants of one category (D9: ArmorProficiency, WeaponProficiency,
// ToolProficiency), from GET /proficiencies/labels, sorted by display name.
// Only supports feat prerequisite categories (ARMOR/WEAPON/TOOL).
export function proficiencyChoices(
  category: ProficiencyCategory,
  labels: ProficiencyLabelsDTO | null,
): { value: string; label: string }[] {
  if (!labels) return [];
  const categoryMap: Record<string, Record<string, string> | undefined> = {
    ARMOR: labels.armorProficiencies,
    WEAPON: labels.weaponProficiencies,
    TOOL: labels.toolProficiencies,
  };
  const map = categoryMap[category];
  if (!map) return [];
  return Object.keys(map)
    .map((value) => ({ value, label: proficiencyLabel(value, map) }))
    .sort((a, b) => a.label.localeCompare(b.label));
}
