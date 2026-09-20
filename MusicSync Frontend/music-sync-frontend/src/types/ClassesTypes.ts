import {
  Conditions,
  ModificationType,
  SenseType,
  SpeedType,
} from "@/types/CharacterSheetTypes";

export type ActionType = "ACTION"| "BONUS_ACTION" | "REACTION" | "FREE_ACTION";
export type RegainAt = "LONG_REST" | "SHORT_REST" | "DAWN" | "NEVER";
export type TimeUnit = "SECONDS" | "MINUTES" | "HOURS" | "DAYS" | "ROUNDS";
export type Die = "NONE" | "D4" | "D6" | "D8" | "D10" | "D12" | "D20";
export type MainAbility = "STR" | "DEX" | "CON" | "INT" | "WIS" | "CHA";
export type DamageType =
  | "ACID" | "BLUDGEONING" | "COLD" | "FIRE" | "FORCE" | "LIGHTNING"
  | "NECROTIC" | "PIERCING" | "POISON" | "PSYCHIC" | "RADIANT"
  | "SLASHING" | "THUNDER";

export const ACTION_TYPES: ActionType[] = ["ACTION", "BONUS_ACTION", "REACTION", "FREE_ACTION"];
export const REGAIN_AT_OPTIONS: RegainAt[] = ["LONG_REST", "SHORT_REST", "DAWN", "NEVER"];
export const TIME_UNITS: TimeUnit[] = ["SECONDS", "MINUTES", "HOURS", "DAYS", "ROUNDS"];
export const DICE: Die[] = ["NONE", "D4", "D6", "D8", "D10", "D12", "D20"];
export const MAIN_ABILITIES: MainAbility[] = ["STR", "DEX", "CON", "INT", "WIS", "CHA"];
export const DAMAGE_TYPES: DamageType[] = [
  "ACID", "BLUDGEONING", "COLD", "FIRE", "FORCE", "LIGHTNING",
  "NECROTIC", "PIERCING", "POISON", "PSYCHIC", "RADIANT",
  "SLASHING", "THUNDER",
];

export interface DamageDTO {
  id: number;
  die: Die;
  amount: number;
  baseDamage: number | null;
  damageType: DamageType;
}

export interface ActionDTO {
  id: number;
  // Short label, separate from description. Backend column is NOT NULL;
  // every response carries it.
  name: string;
  actionType: ActionType;
  isAttack: boolean;
  description: string;
  parentActionId: number | null;
  mainAbility: MainAbility | null;
  range: number | null;
  durationAmount: number | null;
  durationUnit: TimeUnit | null;
  damages: DamageDTO[];
  // Item actions only; always false for class Feature actions.
  requiresAttunement: boolean;
  // Stored only, not applied to any roll yet. null unless isAttack.
  attackModifier: number | null;
  // true only for the attack a WEAPON item generates; read-only.
  weaponAttack: boolean;
}

export interface FeatureDTO {
  id: number;
  // Short label, separate from description. Backend column is NOT NULL;
  // every response carries it.
  name: string;
  level: number;
  description: string;
  maxUses: number | null;
  regainAt: RegainAt | null;
  actions: ActionDTO[];
  passives: PassiveDTO[];
}

// A homebrew class has no SRD definition to derive spell slots from, so the
// DM sets its caster progression directly. null means no DM has ever set it
// -- distinct from NONE, which means a DM decided the class does not cast.
// The backend preserves that distinction; see UpdateClassRequestDTO.
export type CasterProgression = "NONE" | "FULL" | "HALF" | "HALF_UP" | "THIRD" | "PACT";

export const CASTER_PROGRESSIONS: CasterProgression[] = [
  "NONE", "FULL", "HALF", "HALF_UP", "THIRD", "PACT",
];

export const CASTER_PROGRESSION_LABELS: Record<CasterProgression, string> = {
  NONE: "Non-caster",
  FULL: "Full caster (Bard, Cleric, Druid, Sorcerer, Wizard)",
  HALF: "Half caster (Paladin, Ranger)",
  HALF_UP: "Half caster, rounded up (Artificer)",
  THIRD: "Third caster (Eldritch Knight, Arcane Trickster)",
  PACT: "Pact Magic (Warlock)",
};

export interface ClassDTO {
  id: number;
  campaignId: number;
  name: string;
  casterProgression: CasterProgression | null;
  features: FeatureDTO[];
}

export interface CreateClassRequestDTO {
  name: string;
}

// PUT /{campaignId}/classes/{classId}. name is required (the backend
// rejects null/blank with 400). casterProgression is a partial update:
// omitting it (or sending null) leaves the stored value unchanged rather
// than clearing it -- the rename flow relies on that by sending only
// { name }. Was RenameClassRequestDTO before the backend widened the PUT
// contract to also carry casterProgression.
export interface UpdateClassRequestDTO {
  name: string;
  casterProgression?: CasterProgression | null;
}

export interface FeatureRequestDTO {
  // Optional here to match the other fields' style, but the backend
  // requires it on create and rejects blank -- do not make the form
  // treat it as optional.
  name?: string;
  level: number;
  description: string;
  maxUses?: number | null;
  regainAt?: RegainAt | null;
}

export interface DamageRequestDTO {
  die: Die;
  amount: number;
  baseDamage?: number | null;
  damageType: DamageType;
}

export interface ActionRequestDTO {
  // Optional here to match the other fields' style, but the backend
  // requires it on create and rejects blank -- do not make the form
  // treat it as optional.
  name?: string;
  actionType: ActionType;
  isAttack: boolean;
  description: string;
  parentActionId?: number | null;
  mainAbility?: MainAbility;
  range?: number;
  durationAmount?: number;
  durationUnit?: TimeUnit;
  damages?: DamageRequestDTO[];
  attackModifier?: number;
  requiresAttunement?: boolean;
}

// --- Passives & Effects (MUSYNC-166) ---------------------------------------
// Conditions / SpeedType / SenseType / ModificationType are the same value
// sets the character sheet already uses, so they're reused rather than
// redeclared.

export type EffectType = "MODIFICATION" | "CONDITION" | "SPELL";
export type ModificationTargetType =
  | "ADJUSTABLE_VALUE" | "SKILL" | "SAVING_THROW" | "SPEED" | "SENSE";
export type AdjustableValue =
  | "STRENGTH" | "DEXTERITY" | "CONSTITUTION" | "INTELLIGENCE"
  | "WISDOM" | "CHARISMA" | "ARMOR_CLASS" | "INITIATIVE";
export type ValueSource = "FLAT" | "ABILITY_MODIFIER" | "PROFICIENCY_BONUS";
export type ConditionEffectMode = "APPLY" | "IMMUNE" | "ADVANTAGE_AGAINST";
export type SpellAccessType = "PERMANENT" | "LIMITED";

export const EFFECT_TYPES: EffectType[] = ["MODIFICATION", "CONDITION", "SPELL"];
export const MODIFICATION_TARGET_TYPES: ModificationTargetType[] = [
  "ADJUSTABLE_VALUE", "SKILL", "SAVING_THROW", "SPEED", "SENSE",
];
export const ADJUSTABLE_VALUES: AdjustableValue[] = [
  "STRENGTH", "DEXTERITY", "CONSTITUTION", "INTELLIGENCE",
  "WISDOM", "CHARISMA", "ARMOR_CLASS", "INITIATIVE",
];
export const MODIFICATION_TYPES: ModificationType[] = ["BONUS", "SET_BASE", "OVERRIDE"];
export const VALUE_SOURCES: ValueSource[] = ["FLAT", "ABILITY_MODIFIER", "PROFICIENCY_BONUS"];
export const CONDITION_EFFECT_MODES: ConditionEffectMode[] = [
  "APPLY", "IMMUNE", "ADVANTAGE_AGAINST",
];
export const CONDITIONS: Conditions[] = [
  "BLINDED", "CHARMED", "DEAFENED", "EXHAUSTION", "FRIGHTENED", "GRAPPLED",
  "INCAPACITATED", "INVISIBLE", "PARALYZED", "PETRIFIED", "POISONED",
  "PRONE", "RESTRAINED", "STUNNED", "UNCONSCIOUS",
];
export const SPEED_TYPES: SpeedType[] = ["WALKING", "SWIMMING", "CLIMBING", "FLYING", "BURROWING"];
export const SENSE_TYPES: SenseType[] = ["DARKVISION", "BLINDSIGHT", "TREMORSENSE", "TRUESIGHT"];
export const SPELL_ACCESS_TYPES: SpellAccessType[] = ["PERMANENT", "LIMITED"];

export interface ModificationEffectDTO {
  id: number;
  effectType: "MODIFICATION";
  targetType: ModificationTargetType;
  adjustableValue: AdjustableValue | null;
  skillDefinitionId: number | null;
  savingThrowAbility: MainAbility | null;
  speedType: SpeedType | null;
  senseType: SenseType | null;
  type: ModificationType;
  valueSource: ValueSource;
  flatValue: number | null;
  sourceAbility: MainAbility | null;
  label: string;
}

export interface ConditionEffectDTO {
  id: number;
  effectType: "CONDITION";
  condition: Conditions;
  mode: ConditionEffectMode;
}

export interface SpellEffectDTO {
  id: number;
  effectType: "SPELL";
  spellId: number;
  accessType: SpellAccessType;
  maxUses: number | null;
  regainAt: RegainAt | null;
}

export type EffectDTO = ModificationEffectDTO | ConditionEffectDTO | SpellEffectDTO;

export interface PassiveDTO {
  id: number;
  name: string;
  description: string;
  effects: EffectDTO[];
  requiresAttunement: boolean;
}

export interface PassiveRequestDTO {
  name: string;
  description: string;
  requiresAttunement?: boolean;
}

export interface ModificationEffectRequestDTO {
  effectType: "MODIFICATION";
  targetType: ModificationTargetType;
  adjustableValue?: AdjustableValue;
  skillDefinitionId?: number;
  savingThrowAbility?: MainAbility;
  speedType?: SpeedType;
  senseType?: SenseType;
  type: ModificationType;
  valueSource: ValueSource;
  flatValue?: number;
  sourceAbility?: MainAbility;
  label: string;
}

export interface ConditionEffectRequestDTO {
  effectType: "CONDITION";
  condition: Conditions;
  mode: ConditionEffectMode;
}

export interface SpellEffectRequestDTO {
  effectType: "SPELL";
  spellId: number;
  accessType: SpellAccessType;
  maxUses?: number;
  regainAt?: RegainAt;
}

export type EffectRequestDTO =
  | ModificationEffectRequestDTO
  | ConditionEffectRequestDTO
  | SpellEffectRequestDTO;

// GET /api/skill-definitions (character-sheet-api.md §3) -- global reference data.
export interface SkillDefinitionDTO {
  id: number;
  name: string;
  mainAbility: MainAbility;
}

// The subset of spells-api.md's Spell shape the Effect editor needs.
export interface SpellSummaryDTO {
  id: number;
  campaignId: number | null;
  name: string;
  level: number;
}
