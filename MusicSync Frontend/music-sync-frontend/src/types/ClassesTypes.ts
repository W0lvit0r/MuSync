export type ActionType = "ACTION" | "BONUS_ACTION" | "REACTION" | "FREE_ACTION";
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
  actionType: ActionType;
  isAttack: boolean;
  description: string;
  parentActionId: number | null;
  mainAbility: MainAbility | null;
  range: number | null;
  durationAmount: number | null;
  durationUnit: TimeUnit | null;
  damages: DamageDTO[];
}

export interface FeatureDTO {
  id: number;
  level: number;
  description: string;
  maxUses: number | null;
  regainAt: RegainAt | null;
  actions: ActionDTO[];
}

export interface ClassDTO {
  id: number;
  campaignId: number;
  name: string;
  features: FeatureDTO[];
}

export interface CreateClassRequestDTO {
  name: string;
}

export interface RenameClassRequestDTO {
  name: string;
}

export interface FeatureRequestDTO {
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
  actionType: ActionType;
  isAttack: boolean;
  description: string;
  parentActionId?: number | null;
  mainAbility?: MainAbility;
  range?: number;
  durationAmount?: number;
  durationUnit?: TimeUnit;
  damages?: DamageRequestDTO[];
}
