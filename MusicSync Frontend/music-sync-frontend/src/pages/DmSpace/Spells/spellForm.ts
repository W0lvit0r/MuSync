import {
  AreaOfEffectShape,
  CastingTime,
  RangeType,
  SpellDTO,
  SpellDurationUnit,
  SpellRequestDTO,
  SpellSchool,
} from "@/types/SpellsTypes";

export type SpellFormMode = "create" | "edit" | "copy";

export interface SpellFormState {
  name: string;
  level: number;
  school: SpellSchool;
  castingTime: CastingTime;
  castingTimeAmount: number;
  rangeType: RangeType;
  rangeFeet: number;
  areaOfEffectShape: AreaOfEffectShape;
  areaOfEffectSize: number;
  areaOfEffectSize2: number;
  verbalComponent: boolean;
  somaticComponent: boolean;
  materialComponent: boolean;
  materialDescription: string;
  concentration: boolean;
  ritual: boolean;
  duration: number;
  durationUnit: SpellDurationUnit;
  description: string;
  higherLevelDescription: string;
}

export interface SpellFormVisibility {
  rangeFeet: boolean;
  areaOfEffectSize: boolean;
  areaOfEffectSize2: boolean;
  materialDescription: boolean;
  duration: boolean;
}

export const EMPTY_SPELL_FORM: SpellFormState = {
  name: "",
  level: 0,
  school: "ABJURATION",
  castingTime: "ACTION",
  castingTimeAmount: 1,
  rangeType: "RANGED",
  rangeFeet: 30,
  areaOfEffectShape: "NONE",
  areaOfEffectSize: 0,
  areaOfEffectSize2: 0,
  verbalComponent: false,
  somaticComponent: false,
  materialComponent: false,
  materialDescription: "",
  concentration: false,
  ritual: false,
  duration: 0,
  durationUnit: "INSTANTANEOUS",
  description: "",
  higherLevelDescription: "",
};

export const COPY_NAME_SUFFIX = " (Homebrew)";

const NUMBER_ERROR = "Distances, sizes and durations must be whole numbers of 0 or more.";

export function spellFormFromSpell(spell: SpellDTO, mode: SpellFormMode): SpellFormState {
  return {
    name: mode === "copy" ? `${spell.name}${COPY_NAME_SUFFIX}` : spell.name,
    level: spell.level,
    school: spell.school,
    castingTime: spell.castingTime,
    castingTimeAmount: spell.castingTimeAmount,
    rangeType: spell.rangeType,
    rangeFeet: spell.rangeFeet ?? EMPTY_SPELL_FORM.rangeFeet,
    areaOfEffectShape: spell.areaOfEffectShape,
    areaOfEffectSize: spell.areaOfEffectSize ?? EMPTY_SPELL_FORM.areaOfEffectSize,
    areaOfEffectSize2: spell.areaOfEffectSize2 ?? EMPTY_SPELL_FORM.areaOfEffectSize2,
    verbalComponent: spell.verbalComponent,
    somaticComponent: spell.somaticComponent,
    materialComponent: spell.materialComponent,
    materialDescription: spell.materialDescription ?? "",
    concentration: spell.concentration,
    ritual: spell.ritual,
    duration: spell.duration,
    durationUnit: spell.durationUnit,
    description: spell.description,
    higherLevelDescription: spell.higherLevelDescription ?? "",
  };
}

export function spellFormVisibility(form: SpellFormState): SpellFormVisibility {
  return {
    rangeFeet: form.rangeType === "RANGED",
    areaOfEffectSize: form.areaOfEffectShape !== "NONE",
    areaOfEffectSize2: form.areaOfEffectShape === "LINE",
    materialDescription: form.materialComponent,
    duration: form.durationUnit !== "INSTANTANEOUS" && form.durationUnit !== "UNTIL_DISPELLED",
  };
}

function isWholeAtLeast(value: number, min: number): boolean {
  return Number.isInteger(value) && value >= min;
}

export function validateSpellForm(form: SpellFormState): string | null {
  if (!form.name.trim()) return "Name is required.";
  if (!isWholeAtLeast(form.level, 0) || form.level > 9) {
    return "Level must be between 0 and 9.";
  }
  if (!isWholeAtLeast(form.castingTimeAmount, 1)) {
    return "Casting time amount must be a whole number of at least 1.";
  }
  const visible = spellFormVisibility(form);
  const visibleNumbers: number[] = [];
  if (visible.rangeFeet) visibleNumbers.push(form.rangeFeet);
  if (visible.areaOfEffectSize) visibleNumbers.push(form.areaOfEffectSize);
  if (visible.areaOfEffectSize2) visibleNumbers.push(form.areaOfEffectSize2);
  if (visible.duration) visibleNumbers.push(form.duration);
  if (visibleNumbers.some((n) => !isWholeAtLeast(n, 0))) return NUMBER_ERROR;
  return null;
}

function blankToNull(value: string): string | null {
  const trimmed = value.trim();
  return trimmed ? trimmed : null;
}

// Hidden fields are cleared rather than sent with stale values: nullable
// ones become null, the non-nullable duration becomes 0.
export function buildSpellRequest(form: SpellFormState): SpellRequestDTO {
  const visible = spellFormVisibility(form);
  return {
    name: form.name.trim(),
    level: form.level,
    school: form.school,
    castingTime: form.castingTime,
    castingTimeAmount: form.castingTimeAmount,
    rangeType: form.rangeType,
    rangeFeet: visible.rangeFeet ? form.rangeFeet : null,
    areaOfEffectShape: form.areaOfEffectShape,
    areaOfEffectSize: visible.areaOfEffectSize ? form.areaOfEffectSize : null,
    areaOfEffectSize2: visible.areaOfEffectSize2 ? form.areaOfEffectSize2 : null,
    verbalComponent: form.verbalComponent,
    somaticComponent: form.somaticComponent,
    materialComponent: form.materialComponent,
    materialDescription: visible.materialDescription ? blankToNull(form.materialDescription) : null,
    concentration: form.concentration,
    ritual: form.ritual,
    duration: visible.duration ? form.duration : 0,
    durationUnit: form.durationUnit,
    description: form.description.trim(),
    higherLevelDescription: blankToNull(form.higherLevelDescription),
  };
}
