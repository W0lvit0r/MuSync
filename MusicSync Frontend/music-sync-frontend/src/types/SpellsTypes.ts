export type SpellSchool =
  | "ABJURATION"
  | "CONJURATION"
  | "DIVINATION"
  | "ENCHANTMENT"
  | "EVOCATION"
  | "ILLUSION"
  | "NECROMANCY"
  | "TRANSMUTATION";
export type CastingTime = "ACTION" | "BONUS_ACTION" | "REACTION" | "MINUTE" | "HOUR";
export type RangeType = "SELF" | "TOUCH" | "SIGHT" | "UNLIMITED" | "RANGED";
export type AreaOfEffectShape = "NONE" | "CONE" | "CUBE" | "CYLINDER" | "LINE" | "SPHERE";
// Named apart from ClassesTypes' TimeUnit, which has different values.
export type SpellDurationUnit =
  | "INSTANTANEOUS"
  | "ROUND"
  | "MINUTE"
  | "HOUR"
  | "DAY"
  | "UNTIL_DISPELLED";

export const SPELL_SCHOOLS: SpellSchool[] = [
  "ABJURATION",
  "CONJURATION",
  "DIVINATION",
  "ENCHANTMENT",
  "EVOCATION",
  "ILLUSION",
  "NECROMANCY",
  "TRANSMUTATION",
];
export const CASTING_TIMES: CastingTime[] = ["ACTION", "BONUS_ACTION", "REACTION", "MINUTE", "HOUR"];
export const RANGE_TYPES: RangeType[] = ["SELF", "TOUCH", "SIGHT", "UNLIMITED", "RANGED"];
export const AOE_SHAPES: AreaOfEffectShape[] = ["NONE", "CONE", "CUBE", "CYLINDER", "LINE", "SPHERE"];
export const SPELL_DURATION_UNITS: SpellDurationUnit[] = [
  "INSTANTANEOUS",
  "ROUND",
  "MINUTE",
  "HOUR",
  "DAY",
  "UNTIL_DISPELLED",
];
export const SPELL_LEVELS: number[] = [0, 1, 2, 3, 4, 5, 6, 7, 8, 9];

export const SPELL_SCHOOL_LABELS: Record<SpellSchool, string> = {
  ABJURATION: "Abjuration",
  CONJURATION: "Conjuration",
  DIVINATION: "Divination",
  ENCHANTMENT: "Enchantment",
  EVOCATION: "Evocation",
  ILLUSION: "Illusion",
  NECROMANCY: "Necromancy",
  TRANSMUTATION: "Transmutation",
};
export const CASTING_TIME_LABELS: Record<CastingTime, string> = {
  ACTION: "Action",
  BONUS_ACTION: "Bonus Action",
  REACTION: "Reaction",
  MINUTE: "Minute",
  HOUR: "Hour",
};
export const RANGE_TYPE_LABELS: Record<RangeType, string> = {
  SELF: "Self",
  TOUCH: "Touch",
  SIGHT: "Sight",
  UNLIMITED: "Unlimited",
  RANGED: "Ranged",
};
export const AOE_SHAPE_LABELS: Record<AreaOfEffectShape, string> = {
  NONE: "None",
  CONE: "Cone",
  CUBE: "Cube",
  CYLINDER: "Cylinder",
  LINE: "Line",
  SPHERE: "Sphere",
};
export const SPELL_DURATION_UNIT_LABELS: Record<SpellDurationUnit, string> = {
  INSTANTANEOUS: "Instantaneous",
  ROUND: "Round",
  MINUTE: "Minute",
  HOUR: "Hour",
  DAY: "Day",
  UNTIL_DISPELLED: "Until dispelled",
};

export interface SpellRequestDTO {
  name: string;
  level: number;
  school: SpellSchool;
  castingTime: CastingTime;
  castingTimeAmount: number;
  rangeType: RangeType;
  rangeFeet: number | null;
  areaOfEffectShape: AreaOfEffectShape;
  areaOfEffectSize: number | null;
  areaOfEffectSize2: number | null;
  verbalComponent: boolean;
  somaticComponent: boolean;
  materialComponent: boolean;
  materialDescription: string | null;
  concentration: boolean;
  ritual: boolean;
  duration: number;
  durationUnit: SpellDurationUnit;
  description: string;
  higherLevelDescription: string | null;
}

export interface SpellDTO extends SpellRequestDTO {
  id: number;
  // null = global SRD spell (read-only); a number = this campaign's homebrew.
  campaignId: number | null;
}

export interface IdNameDTO {
  id: number;
  name: string;
}

export interface SpellListDTO {
  id: number;
  campaignId: number;
  name: string;
  globalClasses: IdNameDTO[];
  homebrewClasses: IdNameDTO[];
  spells: IdNameDTO[];
}

export interface PageDTO<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface SpellSearchFilters {
  name: string;
  level: number | null;
  school: SpellSchool | null;
}

export const EMPTY_SPELL_FILTERS: SpellSearchFilters = { name: "", level: null, school: null };
export const SPELL_PAGE_SIZE = 20;

export function isHomebrew(spell: { campaignId: number | null }): boolean {
  return spell.campaignId !== null;
}

export function formatSpellLevel(level: number): string {
  return level === 0 ? "Cantrip" : `Lvl ${level}`;
}
