// Type-only import: the backend's DamageDie enum (NONE, D4, D6, D8, D10,
// D12, D20) is exactly ClassesTypes' Die, so it's reused rather than
// redeclared as a fourth die type. Type-only, so the circular import
// between the two type files is harmless. DamageType and ValueSource are
// reused the same way for SpellDamage below.
import type { Die, DamageType, ValueSource } from "./ClassesTypes";
// Type-only, and circular the same way (CharacterSheetTypes imports SpellDTO
// from this file) -- both files already document that this is harmless for
// type-only imports.
import type { Ability } from "./CharacterSheetTypes";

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

// Mirrors SpellUpcastRowDTO. Every value column is nullable, and a null
// means "unchanged at this level" -- never zero. The backend resolver
// relies on that distinction, so the editor must never send 0 for a
// column the DM left blank.
export interface SpellUpcastRow {
  id: number | null;
  level: number;
  dieAmount: number | null;
  dieType: Die | null;
  flatDamage: number | null;
  quantityOfCasts: number | null;
  targetCount: number | null;
  duration: number | null;
  durationUnit: SpellDurationUnit | null;
  areaSize: number | null;
  concentration: boolean | null;
}

export const EMPTY_UPCAST_ROW: Omit<SpellUpcastRow, "level"> = {
  id: null,
  dieAmount: null,
  dieType: null,
  flatDamage: null,
  quantityOfCasts: null,
  targetCount: null,
  duration: null,
  durationUnit: null,
  areaSize: null,
  concentration: null,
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
  // Optional, deliberately: buildSpellRequest (spellForm.ts) does not load a
  // spell's existing upcast rows into form state, so it must OMIT this key.
  // The backend treats an absent key as "leave unchanged" and an explicit []
  // as "delete every row" -- sending [] from a form that never loaded the
  // rows wipes them. Only the upcast table editor (E2 Task 6), which does
  // load the spell's rows, may send it.
  upcastRows?: SpellUpcastRow[];
  targetCount?: number | null;
}

export type SpellClassification = "ATTACK" | "SAVE" | "BOTH" | "OTHER";

// Spells can heal; ClassesTypes' DamageType (used by Actions) has no HEALING.
export type SpellDamageType = DamageType | "HEALING";

// Mirrors the backend's SpellDamageDTO. One row of a spell's damage --
// either the base (a FLAT row) or a bonus added on top (ABILITY_MODIFIER or
// PROFICIENCY_BONUS). See spellsUtils.ts's formatDamage for how the two are
// told apart.
export interface SpellDamage {
  id: number | null;
  die: Die; // includes "NONE" for flat-only damage
  amount: number;
  baseDamage: number | null;
  damageType: SpellDamageType | null;
  valueSource: ValueSource; // FLAT | ABILITY_MODIFIER | PROFICIENCY_BONUS
  abilityRef: Ability | null;
  castQuantity: number | null;
}

export interface SpellDTO extends SpellRequestDTO {
  id: number;
  // null = global SRD spell (read-only); a number = this campaign's homebrew.
  campaignId: number | null;
  // The response always carries these; narrowing an optional member to
  // required in a subinterface is legal TypeScript.
  upcastRows: SpellUpcastRow[];
  targetCount: number | null;
  // Response-only mechanics fields (spells-e4). Never add these to
  // SpellRequestDTO -- buildSpellRequest (spellForm.ts) is pinned to exactly
  // 20 keys by a test in spellForm.test.ts, and the backend reads an
  // explicit "damages": [] as "delete every damage row".
  attackRoll: boolean;
  saveAbility: Ability | null;
  classification: SpellClassification;
  damages: SpellDamage[];
}

export interface IdNameDTO {
  id: number;
  name: string;
}

export interface SpellListDTO {
  id: number;
  campaignId: number;
  name: string;
  // class-model-merge (D10): global and homebrew classes are the same
  // entity now, so the two separate lists collapsed into one.
  classes: IdNameDTO[];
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
