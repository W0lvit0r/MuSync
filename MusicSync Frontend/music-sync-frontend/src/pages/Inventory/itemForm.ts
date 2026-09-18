import { DamageType, Die, MainAbility } from "@/types/ClassesTypes";
import {
  ArmorStatsRequestDTO,
  BaseArmorDTO,
  BaseWeaponDTO,
  CatalogItemDTO,
  CatalogItemRequestDTO,
  ItemCategory,
  ItemType,
  Rarity,
  WEAPON_PROPERTIES,
  WeaponDamageDTO,
  WeaponMastery,
  WeaponProperty,
  WeaponStatsRequestDTO,
} from "@/types/InventoryTypes";

// Numeric inputs are kept as strings so "empty" (= null / no value) is
// representable. The request builders turn them back into numbers.
export interface DamageRowState {
  die: Die;
  amount: string;
  baseDamage: string;
  damageType: DamageType;
}

export interface ArmorFormState {
  baseAC: string;
  // "" = no ability added to AC.
  ability: MainAbility | "";
  // "" = no cap.
  maxAbilityBonus: string;
  flatBonus: string;
  strRequirement: string;
  stealthDisadvantage: boolean;
}

export interface WeaponFormState {
  attackAbility: MainAbility;
  attackModifier: string;
  properties: WeaponProperty[];
  normalRange: string;
  longRange: string;
  // "" = no versatile damage.
  versatileDie: Die | "";
  versatileAmount: string;
  damages: DamageRowState[];
  // "" = no mastery.
  mastery: WeaponMastery | "";
}

export interface ItemFormState {
  name: string;
  description: string;
  value: string;
  weight: string;
  rarity: Rarity;
  isAttunable: boolean;
  category: ItemCategory;
  // Only used for GENERAL_ITEM.
  itemType: ItemType;
  baseArmorId: number | null;
  baseWeaponId: number | null;
  armor: ArmorFormState;
  weapon: WeaponFormState;
}

export interface ItemFormBases {
  armors: BaseArmorDTO[];
  weapons: BaseWeaponDTO[];
}

function numToStr(n: number | null): string {
  return n === null ? "" : String(n);
}

function strToNum(s: string): number | null {
  return s.trim() === "" ? null : Number(s);
}

function emptyArmorState(): ArmorFormState {
  return {
    baseAC: "",
    ability: "",
    maxAbilityBonus: "",
    flatBonus: "0",
    strRequirement: "",
    stealthDisadvantage: false,
  };
}

function emptyWeaponState(): WeaponFormState {
  return {
    attackAbility: "STR",
    attackModifier: "0",
    properties: [],
    normalRange: "",
    longRange: "",
    versatileDie: "",
    versatileAmount: "",
    damages: [],
    mastery: "",
  };
}

export function emptyItemFormState(): ItemFormState {
  return {
    name: "",
    description: "",
    value: "",
    weight: "",
    rarity: "COMMON",
    isAttunable: false,
    category: "GENERAL_ITEM",
    itemType: "GEAR",
    baseArmorId: null,
    baseWeaponId: null,
    armor: emptyArmorState(),
    weapon: emptyWeaponState(),
  };
}

export function newDamageRow(): DamageRowState {
  return { die: "D6", amount: "1", baseDamage: "", damageType: "SLASHING" };
}

type ArmorValues = Pick<
  BaseArmorDTO,
  "baseAC" | "ability" | "maxAbilityBonus" | "flatBonus" | "strRequirement" | "stealthDisadvantage"
>;

function armorFromValues(armor: ArmorValues): ArmorFormState {
  return {
    baseAC: String(armor.baseAC),
    ability: armor.ability ?? "",
    maxAbilityBonus: numToStr(armor.maxAbilityBonus),
    flatBonus: String(armor.flatBonus),
    strRequirement: numToStr(armor.strRequirement),
    stealthDisadvantage: armor.stealthDisadvantage,
  };
}

function damageRow(damage: WeaponDamageDTO): DamageRowState {
  return {
    die: damage.die,
    amount: String(damage.amount),
    baseDamage: numToStr(damage.baseDamage),
    damageType: damage.damageType,
  };
}

function weaponFromBase(base: BaseWeaponDTO): WeaponFormState {
  return {
    attackAbility: base.ranged || base.properties.includes("FINESSE") ? "DEX" : "STR",
    attackModifier: "0",
    properties: [...base.properties],
    normalRange: numToStr(base.normalRange),
    longRange: numToStr(base.longRange),
    versatileDie: base.versatileDie ?? "",
    versatileAmount: numToStr(base.versatileAmount),
    damages: base.damage ? [damageRow(base.damage)] : [],
    mastery: base.mastery ?? "",
  };
}

export function itemToFormState(item: CatalogItemDTO): ItemFormState {
  return {
    name: item.name,
    description: item.description ?? "",
    value: numToStr(item.value),
    weight: numToStr(item.weight),
    rarity: item.rarity,
    isAttunable: item.isAttunable,
    category: item.category,
    itemType: item.itemType ?? "GEAR",
    baseArmorId: item.armor?.baseArmorId ?? null,
    baseWeaponId: item.weapon?.baseWeaponId ?? null,
    armor: item.armor ? armorFromValues(item.armor) : emptyArmorState(),
    weapon: item.weapon
      ? {
          attackAbility: item.weapon.attackAbility,
          attackModifier: String(item.weapon.attackModifier),
          properties: [...item.weapon.properties],
          normalRange: numToStr(item.weapon.normalRange),
          longRange: numToStr(item.weapon.longRange),
          versatileDie: item.weapon.versatileDie ?? "",
          versatileAmount: numToStr(item.weapon.versatileAmount),
          damages: item.weapon.damages.map(damageRow),
          mastery: item.weapon.mastery ?? "",
        }
      : emptyWeaponState(),
  };
}

export function applyBaseArmor(state: ItemFormState, base: BaseArmorDTO): ItemFormState {
  return {
    ...state,
    baseArmorId: base.id,
    armor: armorFromValues(base),
    weight: numToStr(base.weight),
    value: numToStr(base.value),
  };
}

export function applyBaseWeapon(state: ItemFormState, base: BaseWeaponDTO): ItemFormState {
  return {
    ...state,
    baseWeaponId: base.id,
    weapon: weaponFromBase(base),
    weight: numToStr(base.weight),
    value: numToStr(base.value),
  };
}

function sameJson(a: unknown, b: unknown): boolean {
  return JSON.stringify(a) === JSON.stringify(b);
}

// Whether picking another base would throw away edits the DM made to the
// armor/weapon section of the currently picked base.
export function sectionDiffersFromBase(state: ItemFormState, bases: ItemFormBases): boolean {
  if (state.category === "ARMOR") {
    const base = bases.armors.find((b) => b.id === state.baseArmorId);
    return base !== undefined && !sameJson(state.armor, armorFromValues(base));
  }
  if (state.category === "WEAPON") {
    const base = bases.weapons.find((b) => b.id === state.baseWeaponId);
    return base !== undefined && !sameJson(state.weapon, weaponFromBase(base));
  }
  return false;
}

export function toggleWeaponProperty(
  list: WeaponProperty[],
  property: WeaponProperty,
  on: boolean,
): WeaponProperty[] {
  return WEAPON_PROPERTIES.filter((p) => (p === property ? on : list.includes(p)));
}

// --- Validation ------------------------------------------------------------

function isBlank(s: string): boolean {
  return s.trim() === "";
}

function isNonNegativeNumber(s: string): boolean {
  const n = Number(s);
  return Number.isFinite(n) && n >= 0;
}

function isWholeNumber(s: string): boolean {
  return !isBlank(s) && Number.isInteger(Number(s));
}

function isNonNegativeWhole(s: string): boolean {
  return isWholeNumber(s) && Number(s) >= 0;
}

function validateArmor(armor: ArmorFormState): string | null {
  if (isBlank(armor.baseAC)) return "Base AC is required.";
  if (!isNonNegativeWhole(armor.baseAC)) return "Base AC must be a non-negative whole number.";
  if (!isWholeNumber(armor.flatBonus)) return "Flat bonus must be a whole number.";
  if (armor.ability && !isBlank(armor.maxAbilityBonus) && !isNonNegativeWhole(armor.maxAbilityBonus)) {
    return "Max ability bonus must be a non-negative whole number.";
  }
  if (!isBlank(armor.strRequirement) && !isNonNegativeWhole(armor.strRequirement)) {
    return "STR requirement must be a non-negative whole number.";
  }
  return null;
}

function validateWeapon(weapon: WeaponFormState): string | null {
  if (!isWholeNumber(weapon.attackModifier)) return "Attack modifier must be a whole number.";
  if (!isBlank(weapon.normalRange) && !isNonNegativeWhole(weapon.normalRange)) {
    return "Normal range must be a non-negative whole number.";
  }
  if (!isBlank(weapon.longRange)) {
    if (isBlank(weapon.normalRange)) return "Long range requires a normal range.";
    if (!isWholeNumber(weapon.longRange) || Number(weapon.longRange) < Number(weapon.normalRange)) {
      return "Long range must be at least the normal range.";
    }
  }
  if ((weapon.versatileDie === "") !== isBlank(weapon.versatileAmount)) {
    return "Versatile die and amount must be set together.";
  }
  if (!isBlank(weapon.versatileAmount) && !isNonNegativeWhole(weapon.versatileAmount)) {
    return "Versatile amount must be a non-negative whole number.";
  }
  if (weapon.damages.length > 2) return "A weapon can have at most two damages.";
  for (const damage of weapon.damages) {
    if (!isNonNegativeWhole(damage.amount)) {
      return "Damage amount must be a non-negative whole number.";
    }
    if (!isBlank(damage.baseDamage) && !isWholeNumber(damage.baseDamage)) {
      return "Flat damage must be a whole number.";
    }
  }
  return null;
}

export function validateItemForm(state: ItemFormState): string | null {
  if (isBlank(state.name)) return "Name is required.";
  if (!isBlank(state.value)) {
    if (!isNonNegativeNumber(state.value)) return "Value must be a non-negative number.";
    if (!/^\d+(\.\d{1,2})?$/.test(state.value.trim())) {
      return "Value can have at most 2 decimal places.";
    }
    if (Number(state.value) >= 100000000) return "Value must be less than 100000000.";
  }
  if (!isBlank(state.weight) && !isNonNegativeNumber(state.weight)) {
    return "Weight must be a non-negative number.";
  }
  if (state.category === "ARMOR") {
    if (state.baseArmorId === null) return "Pick a base armor.";
    return validateArmor(state.armor);
  }
  if (state.category === "WEAPON") {
    if (state.baseWeaponId === null) return "Pick a base weapon.";
    return validateWeapon(state.weapon);
  }
  return null;
}

// --- Request building --------------------------------------------------------
// Both builders assume validateItemForm passed.

type FullArmorRequest = Required<Omit<ArmorStatsRequestDTO, "baseArmorId">>;
type FullWeaponRequest = Required<Omit<WeaponStatsRequestDTO, "baseWeaponId">>;

function armorRequest(armor: ArmorFormState): FullArmorRequest {
  return {
    baseAC: Number(armor.baseAC),
    ability: armor.ability || null,
    // A cap means nothing without an ability (contract §4.2).
    maxAbilityBonus: armor.ability ? strToNum(armor.maxAbilityBonus) : null,
    flatBonus: Number(armor.flatBonus),
    strRequirement: strToNum(armor.strRequirement),
    stealthDisadvantage: armor.stealthDisadvantage,
  };
}

function weaponRequest(weapon: WeaponFormState): FullWeaponRequest {
  return {
    attackAbility: weapon.attackAbility,
    attackModifier: Number(weapon.attackModifier),
    properties: weapon.properties,
    normalRange: strToNum(weapon.normalRange),
    longRange: strToNum(weapon.longRange),
    versatileDie: weapon.versatileDie || null,
    versatileAmount: strToNum(weapon.versatileAmount),
    damages: weapon.damages.map((d) => ({
      die: d.die,
      amount: Number(d.amount),
      baseDamage: strToNum(d.baseDamage),
      damageType: d.damageType,
    })),
    mastery: weapon.mastery || null,
  };
}

// The keys of `next` whose value differs from `prev` (lists compared whole).
function diffFields<T extends object>(next: T, prev: T): Partial<T> {
  const diff: Partial<T> = {};
  for (const key of Object.keys(next) as (keyof T)[]) {
    if (!sameJson(next[key], prev[key])) diff[key] = next[key];
  }
  return diff;
}

function trimmedOrNull(s: string): string | null {
  return s.trim() === "" ? null : s.trim();
}

export function buildCreateRequest(
  state: ItemFormState,
  bases: ItemFormBases,
): CatalogItemRequestDTO {
  const body: CatalogItemRequestDTO = {
    name: state.name.trim(),
    category: state.category,
    rarity: state.rarity,
    isAttunable: state.isAttunable,
  };
  const description = trimmedOrNull(state.description);
  if (description !== null) body.description = description;
  const value = strToNum(state.value);
  const weight = strToNum(state.weight);

  if (state.category === "GENERAL_ITEM") {
    body.itemType = state.itemType;
    if (value !== null) body.value = value;
    if (weight !== null) body.weight = weight;
    return body;
  }

  // ARMOR/WEAPON: the server copies the base's values, so only what the DM
  // changed is sent on top of the base id.
  if (state.category === "ARMOR") {
    const base = bases.armors.find((b) => b.id === state.baseArmorId) as BaseArmorDTO;
    if (value !== base.value) body.value = value;
    if (weight !== base.weight) body.weight = weight;
    body.armor = {
      baseArmorId: base.id,
      ...diffFields(armorRequest(state.armor), armorRequest(armorFromValues(base))),
    };
    return body;
  }

  const base = bases.weapons.find((b) => b.id === state.baseWeaponId) as BaseWeaponDTO;
  if (value !== base.value) body.value = value;
  if (weight !== base.weight) body.weight = weight;
  body.weapon = {
    baseWeaponId: base.id,
    ...diffFields(weaponRequest(state.weapon), weaponRequest(weaponFromBase(base))),
    // The server defaults melee weapons to STR; our DEX pick for finesse
    // weapons would be lost if this were diffed away.
    attackAbility: state.weapon.attackAbility,
  };
  return body;
}

// Tri-state PUT (contract §4): unchanged fields are left out, emptied
// clearable fields are sent as null, lists are sent whole. A changed base
// only swaps the reference server-side, so all section values are sent too.
export function buildUpdateRequest(
  state: ItemFormState,
  item: CatalogItemDTO,
): CatalogItemRequestDTO {
  const prev = itemToFormState(item);
  const body: CatalogItemRequestDTO = {};

  if (state.name.trim() !== item.name) body.name = state.name.trim();
  const description = trimmedOrNull(state.description);
  if (description !== item.description) body.description = description;
  if (state.rarity !== item.rarity) body.rarity = state.rarity;
  if (state.isAttunable !== item.isAttunable) body.isAttunable = state.isAttunable;
  if (state.category === "GENERAL_ITEM" && state.itemType !== item.itemType) {
    body.itemType = state.itemType;
  }
  const value = strToNum(state.value);
  if (value !== item.value) body.value = value;
  const weight = strToNum(state.weight);
  if (weight !== item.weight) body.weight = weight;

  if (state.category === "ARMOR" && state.baseArmorId !== null) {
    const next = armorRequest(state.armor);
    const armor: ArmorStatsRequestDTO =
      state.baseArmorId !== prev.baseArmorId
        ? { baseArmorId: state.baseArmorId, ...next }
        : diffFields(next, armorRequest(prev.armor));
    if (Object.keys(armor).length > 0) body.armor = armor;
  }

  if (state.category === "WEAPON" && state.baseWeaponId !== null) {
    const next = weaponRequest(state.weapon);
    const weapon: WeaponStatsRequestDTO =
      state.baseWeaponId !== prev.baseWeaponId
        ? { baseWeaponId: state.baseWeaponId, ...next }
        : diffFields(next, weaponRequest(prev.weapon));
    if (Object.keys(weapon).length > 0) body.weapon = weapon;
  }

  return body;
}
