import {
  ActionDTO,
  DamageType,
  Die,
  MainAbility,
  PassiveDTO,
  RegainAt,
  UsesSource,
  UseRowDTO,
} from "@/types/ClassesTypes";
import type { Ability } from "@/types/CharacterSheetTypes";

// --- Enums (items-inventory-api.md §2) --------------------------------------

export type ItemCategory = "GENERAL_ITEM" | "ARMOR" | "WEAPON";
export const ITEM_CATEGORIES: ItemCategory[] = ["GENERAL_ITEM", "ARMOR", "WEAPON"];
export const ITEM_CATEGORY_LABELS: Record<ItemCategory, string> = {
  GENERAL_ITEM: "General",
  ARMOR: "Armor",
  WEAPON: "Weapon",
};

export type ItemType = "GEAR" | "MAGIC_ITEMS" | "SPELLSCROLLS" | "INGREDIENTS" | "MISC";
export const ITEM_TYPES: ItemType[] = ["GEAR", "MAGIC_ITEMS", "SPELLSCROLLS", "INGREDIENTS", "MISC"];
export const ITEM_TYPE_LABELS: Record<ItemType, string> = {
  GEAR: "Gear",
  MAGIC_ITEMS: "Magic Items",
  SPELLSCROLLS: "Spellscrolls",
  INGREDIENTS: "Ingredients",
  MISC: "Misc",
};

export type Rarity =
  | "COMMON" | "UNCOMMON" | "RARE" | "VERY_RARE"
  | "LEGENDARY" | "ARTIFACT" | "UNKNOWN" | "VARIES";
export const RARITIES: Rarity[] = [
  "COMMON", "UNCOMMON", "RARE", "VERY_RARE",
  "LEGENDARY", "ARTIFACT", "UNKNOWN", "VARIES",
];
export const RARITY_LABELS: Record<Rarity, string> = {
  COMMON: "Common",
  UNCOMMON: "Uncommon",
  RARE: "Rare",
  VERY_RARE: "Very Rare",
  LEGENDARY: "Legendary",
  ARTIFACT: "Artifact",
  UNKNOWN: "Unknown",
  VARIES: "Varies",
};

export type ArmorType =
  | "PADDED" | "LEATHER" | "STUDDED_LEATHER" | "HIDE" | "CHAIN_SHIRT"
  | "SCALE_MAIL" | "BREASTPLATE" | "HALF_PLATE" | "RING_MAIL"
  | "CHAIN_MAIL" | "SPLINT" | "PLATE" | "SHIELD";
export const ARMOR_TYPE_LABELS: Record<ArmorType, string> = {
  PADDED: "Padded",
  LEATHER: "Leather",
  STUDDED_LEATHER: "Studded Leather",
  HIDE: "Hide",
  CHAIN_SHIRT: "Chain Shirt",
  SCALE_MAIL: "Scale Mail",
  BREASTPLATE: "Breastplate",
  HALF_PLATE: "Half Plate",
  RING_MAIL: "Ring Mail",
  CHAIN_MAIL: "Chain Mail",
  SPLINT: "Splint",
  PLATE: "Plate",
  SHIELD: "Shield",
};

export type ArmorClassification = "LIGHT" | "MEDIUM" | "HEAVY" | "SHIELD";
export const ARMOR_CLASSIFICATION_LABELS: Record<ArmorClassification, string> = {
  LIGHT: "Light",
  MEDIUM: "Medium",
  HEAVY: "Heavy",
  SHIELD: "Shield",
};
// Shields aren't supported by the BE yet, so the form only offers these.
export const SUPPORTED_ARMOR_CLASSIFICATIONS: ArmorClassification[] = ["LIGHT", "MEDIUM", "HEAVY"];

export type WeaponType =
  | "CLUB" | "DAGGER" | "GREATCLUB" | "HANDAXE" | "JAVELIN" | "LIGHT_HAMMER"
  | "MACE" | "QUARTERSTAFF" | "SICKLE" | "SPEAR" | "CROSSBOW_LIGHT" | "DART"
  | "SHORTBOW" | "SLING" | "BATTLEAXE" | "FLAIL" | "GLAIVE" | "GREATAXE"
  | "GREATSWORD" | "HALBERD" | "LANCE" | "LONGSWORD" | "MAUL" | "MORNINGSTAR"
  | "PIKE" | "RAPIER" | "SCIMITAR" | "SHORTSWORD" | "TRIDENT" | "WAR_PICK"
  | "WARHAMMER" | "WHIP" | "BLOWGUN" | "CROSSBOW_HAND" | "CROSSBOW_HEAVY"
  | "LONGBOW" | "NET";
export const WEAPON_TYPE_LABELS: Record<WeaponType, string> = {
  CLUB: "Club",
  DAGGER: "Dagger",
  GREATCLUB: "Greatclub",
  HANDAXE: "Handaxe",
  JAVELIN: "Javelin",
  LIGHT_HAMMER: "Light Hammer",
  MACE: "Mace",
  QUARTERSTAFF: "Quarterstaff",
  SICKLE: "Sickle",
  SPEAR: "Spear",
  CROSSBOW_LIGHT: "Crossbow, Light",
  DART: "Dart",
  SHORTBOW: "Shortbow",
  SLING: "Sling",
  BATTLEAXE: "Battleaxe",
  FLAIL: "Flail",
  GLAIVE: "Glaive",
  GREATAXE: "Greataxe",
  GREATSWORD: "Greatsword",
  HALBERD: "Halberd",
  LANCE: "Lance",
  LONGSWORD: "Longsword",
  MAUL: "Maul",
  MORNINGSTAR: "Morningstar",
  PIKE: "Pike",
  RAPIER: "Rapier",
  SCIMITAR: "Scimitar",
  SHORTSWORD: "Shortsword",
  TRIDENT: "Trident",
  WAR_PICK: "War Pick",
  WARHAMMER: "Warhammer",
  WHIP: "Whip",
  BLOWGUN: "Blowgun",
  CROSSBOW_HAND: "Crossbow, Hand",
  CROSSBOW_HEAVY: "Crossbow, Heavy",
  LONGBOW: "Longbow",
  NET: "Net",
};

export type WeaponProperty =
  | "AMMUNITION" | "FINESSE" | "HEAVY" | "LIGHT" | "LOADING"
  | "REACH" | "SPECIAL" | "THROWN" | "TWO_HANDED" | "VERSATILE";
// Same order the BE sorts properties in.
export const WEAPON_PROPERTIES: WeaponProperty[] = [
  "AMMUNITION", "FINESSE", "HEAVY", "LIGHT", "LOADING",
  "REACH", "SPECIAL", "THROWN", "TWO_HANDED", "VERSATILE",
];
export const WEAPON_PROPERTY_LABELS: Record<WeaponProperty, string> = {
  AMMUNITION: "Ammunition",
  FINESSE: "Finesse",
  HEAVY: "Heavy",
  LIGHT: "Light",
  LOADING: "Loading",
  REACH: "Reach",
  SPECIAL: "Special",
  THROWN: "Thrown",
  TWO_HANDED: "Two-Handed",
  VERSATILE: "Versatile",
};

export type WeaponMastery =
  | "CLEAVE" | "GRAZE" | "NICK" | "PUSH"
  | "SAP" | "SLOW" | "TOPPLE" | "VEX";
export const WEAPON_MASTERIES: WeaponMastery[] = [
  "CLEAVE", "GRAZE", "NICK", "PUSH", "SAP", "SLOW", "TOPPLE", "VEX",
];
export const WEAPON_MASTERY_LABELS: Record<WeaponMastery, string> = {
  CLEAVE: "Cleave",
  GRAZE: "Graze",
  NICK: "Nick",
  PUSH: "Push",
  SAP: "Sap",
  SLOW: "Slow",
  TOPPLE: "Topple",
  VEX: "Vex",
};

// --- Response shapes (§3) ----------------------------------------------------

// userId 0 on an InventoryItemDTO means the campaign's Party Inventory.
export const PARTY_USER_ID = 0;
export const MAX_ATTUNED_ITEMS = 3;
export const MAX_ATTUNABLE_COPIES_PER_ADD = 20;

// amount × die + baseDamage of damageType. Weapons carry no damage ids.
export interface WeaponDamageDTO {
  die: Die;
  amount: number;
  baseDamage: number | null;
  damageType: DamageType;
}

export interface ArmorStatsDTO {
  baseArmorId: number;
  armorType: ArmorType;
  classification: ArmorClassification;
  baseAC: number;
  // null = no ability added (heavy armor).
  ability: MainAbility | null;
  // null = no cap.
  maxAbilityBonus: number | null;
  flatBonus: number;
  strRequirement: number | null;
  stealthDisadvantage: boolean;
}

export interface WeaponStatsDTO {
  baseWeaponId: number;
  weaponType: WeaponType;
  martial: boolean;
  ranged: boolean;
  attackAbility: MainAbility;
  attackModifier: number;
  properties: WeaponProperty[];
  normalRange: number | null;
  longRange: number | null;
  versatileDie: Die | null;
  versatileAmount: number | null;
  damages: WeaponDamageDTO[];
  // Nullable on purpose -- the Net has no mastery, and a DM may clear one.
  mastery: WeaponMastery | null;
}

export interface CatalogItemDTO {
  id: number;
  name: string;
  description: string | null;
  category: ItemCategory;
  // Only set for GENERAL_ITEM.
  itemType: ItemType | null;
  rarity: Rarity;
  weight: number | null;
  // null = global item (seeded, read-only).
  campaignId: number | null;
  // Gold pieces, 2 decimals.
  value: number | null;
  isAttunable: boolean;
  armor: ArmorStatsDTO | null;
  weapon: WeaponStatsDTO | null;
  // No guaranteed order -- see sortItemActions / sortById.
  actions: ActionDTO[];
  passives: PassiveDTO[];
}

export interface BaseArmorDTO {
  id: number;
  armorType: ArmorType;
  name: string;
  classification: ArmorClassification;
  baseAC: number;
  ability: MainAbility | null;
  maxAbilityBonus: number | null;
  flatBonus: number;
  strRequirement: number | null;
  stealthDisadvantage: boolean;
  weight: number;
  value: number;
}

export interface BaseWeaponDTO {
  id: number;
  weaponType: WeaponType;
  name: string;
  martial: boolean;
  ranged: boolean;
  // One damage (not a list); null only for the Net.
  damage: WeaponDamageDTO | null;
  properties: WeaponProperty[];
  normalRange: number | null;
  longRange: number | null;
  versatileDie: Die | null;
  versatileAmount: number | null;
  weight: number;
  value: number;
  // Nullable on purpose -- the Net has no mastery, and a DM may clear one.
  mastery: WeaponMastery | null;
}

export interface InventoryItemDTO {
  // Entry id -- remove/move/attune address entries by this, never by catalogItem.id.
  id: number;
  campaignId: number;
  // The character's owner; PARTY_USER_ID for party entries.
  userId: number;
  catalogItem: CatalogItemDTO;
  // Always 1 for copies of an attunable item.
  quantity: number;
  // null for party entries.
  characterId: number | null;
  attuned: boolean;
}

export interface InventoryCharacterDTO {
  characterId: number;
  name: string | null;
  ownerId: number;
  ownerName: string | null;
}

export type ActionSourceType = "ITEM" | "FEATURE";

export interface CharacterActionDTO {
  sourceType: ActionSourceType;
  // Set on an ITEM row, null on a FEATURE row.
  inventoryEntryId: number | null;
  catalogItemId: number | null;
  itemName: string | null;
  // Set on a FEATURE row, null on an ITEM row.
  featureId: number | null;
  featureName: string | null;
  // Both null unless the Feature is limited-use; both-or-neither.
  featureMaxUses: number | null;
  featureRegainAt: RegainAt | null;
  // The class entry the Feature came through, and that entry's campaign class
  // name — so a multiclassed character's rows can be grouped and labelled.
  classEntryId: number | null;
  className: string | null;
  // Set on rows granted by the linked species (classEntryId is then null and
  // className holds the species' name) — backend species A1.
  speciesId?: number | null;
  // Feats (backend A3): set on rows granted by a linked feat (classEntryId is
  // then null and className holds the feat's name). characterFeatId is the
  // character_feats row; a repeatable feat taken twice sends its rows twice,
  // told apart by it (F1).
  featId?: number | null;
  characterFeatId?: number | null;
  // I4/C1: the backend sends these UNPREFIXED (CharacterActionDTO.java) --
  // only featureMaxUses/featureRegainAt/featureUsed carry the "feature"
  // prefix. Verified against musicsync-common's CharacterActionDTO 2026-09-26
  // after a review found the FE had invented a "featureUses*"/"featureUseRows"
  // prefix that doesn't exist on the wire (would silently blank every
  // feature counter against real data).
  usesSource?: UsesSource | null;
  usesFlat?: number | null;
  usesAbility?: Ability | null;
  usesPerLevelMultiplier?: number | null;
  useRows?: UseRowDTO[];
  featureUsed?: number | null;
  action: ActionDTO;
}

// --- Requests (§4, routes 13-16) ----------------------------------------------
// Item requests are tri-state on PUT: an absent field is kept, null clears a
// clearable field, a value sets it. Lists replace the whole list.

export interface ArmorStatsRequestDTO {
  baseArmorId?: number;
  baseAC?: number;
  ability?: MainAbility | null;
  maxAbilityBonus?: number | null;
  flatBonus?: number;
  strRequirement?: number | null;
  stealthDisadvantage?: boolean;
}

export interface WeaponDamageRequestDTO {
  die: Die;
  amount: number;
  baseDamage?: number | null;
  damageType: DamageType;
}

export interface WeaponStatsRequestDTO {
  baseWeaponId?: number;
  attackAbility?: MainAbility;
  attackModifier?: number;
  properties?: WeaponProperty[];
  normalRange?: number | null;
  longRange?: number | null;
  versatileDie?: Die | null;
  versatileAmount?: number | null;
  damages?: WeaponDamageRequestDTO[];
  // Nullable on purpose -- the Net has no mastery, and a DM may clear one.
  mastery?: WeaponMastery | null;
}

export interface CatalogItemRequestDTO {
  name?: string;
  description?: string | null;
  category?: ItemCategory;
  itemType?: ItemType;
  rarity?: Rarity;
  value?: number | null;
  weight?: number | null;
  isAttunable?: boolean;
  armor?: ArmorStatsRequestDTO;
  weapon?: WeaponStatsRequestDTO;
}

export interface AddInventoryItemRequestDTO {
  catalogItemId: number;
  quantity: number;
}

export interface InventoryQuantityRequestDTO {
  quantity: number;
}

export interface AttunementRequestDTO {
  attuned: boolean;
}

export interface CatalogFilters {
  category?: ItemCategory;
  itemType?: ItemType;
}

// What the inventory view's sidebar has selected.
export type InventorySelection =
  | { kind: "character"; characterId: number }
  | { kind: "party" }
  | { kind: "catalog" };

// --- Helpers -------------------------------------------------------------------

export function isGlobalItem(item: { campaignId: number | null }): boolean {
  return item.campaignId === null;
}

export function countAttuned(entries: InventoryItemDTO[]): number {
  return entries.filter((e) => e.attuned).length;
}

export function sortById<T extends { id: number }>(list: T[]): T[] {
  return [...list].sort((a, b) => a.id - b.id);
}

// The BE sends item actions in no order; the generated weapon attack goes first.
export function sortItemActions(actions: ActionDTO[]): ActionDTO[] {
  return [...actions].sort(
    (a, b) => Number(b.weaponAttack) - Number(a.weaponAttack) || a.id - b.id,
  );
}

export interface AbilityGroup {
  actions: ActionDTO[];
  passives: PassiveDTO[];
}

export function splitByAttunement(item: CatalogItemDTO): {
  always: AbilityGroup;
  attuned: AbilityGroup;
} {
  const actions = sortItemActions(item.actions);
  const passives = sortById(item.passives);
  return {
    always: {
      actions: actions.filter((a) => !a.requiresAttunement),
      passives: passives.filter((p) => !p.requiresAttunement),
    },
    attuned: {
      actions: actions.filter((a) => a.requiresAttunement),
      passives: passives.filter((p) => p.requiresAttunement),
    },
  };
}

export function hasAttunementOnlyAbilities(item: CatalogItemDTO): boolean {
  return (
    item.actions.some((a) => a.requiresAttunement) ||
    item.passives.some((p) => p.requiresAttunement)
  );
}

export function characterLabel(character: InventoryCharacterDTO): string {
  const name = character.name ?? "Unnamed character";
  return character.ownerName ? `${name} · ${character.ownerName}` : name;
}

export function selectionKey(selection: InventorySelection | null): string {
  if (selection === null) return "none";
  return selection.kind === "character"
    ? `character-${selection.characterId}`
    : selection.kind;
}
