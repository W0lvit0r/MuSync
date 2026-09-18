import { AxiosError, AxiosResponse } from "axios";
import { ActionDTO, PassiveDTO } from "@/types/ClassesTypes";
import {
  BaseArmorDTO,
  BaseWeaponDTO,
  CatalogItemDTO,
  InventoryItemDTO,
} from "@/types/InventoryTypes";

export function makeAction(overrides: Partial<ActionDTO> = {}): ActionDTO {
  return {
    id: 1,
    name: "Untitled Action",
    actionType: "ACTION",
    isAttack: false,
    description: "Untitled",
    parentActionId: null,
    mainAbility: null,
    range: null,
    durationAmount: null,
    durationUnit: null,
    damages: [],
    requiresAttunement: false,
    attackModifier: null,
    weaponAttack: false,
    ...overrides,
  };
}

export function makePassive(overrides: Partial<PassiveDTO> = {}): PassiveDTO {
  return {
    id: 1,
    name: "Passive",
    description: "Does a thing.",
    effects: [],
    requiresAttunement: false,
    ...overrides,
  };
}

export function makeItem(overrides: Partial<CatalogItemDTO> = {}): CatalogItemDTO {
  return {
    id: 160,
    name: "Torch",
    description: null,
    category: "GENERAL_ITEM",
    itemType: "GEAR",
    rarity: "COMMON",
    weight: 1,
    campaignId: 1,
    value: 0.01,
    isAttunable: false,
    armor: null,
    weapon: null,
    actions: [],
    passives: [],
    ...overrides,
  };
}

export function makeArmorItem(overrides: Partial<CatalogItemDTO> = {}): CatalogItemDTO {
  return makeItem({
    id: 413,
    name: "Shadowweave Studded Leather",
    category: "ARMOR",
    itemType: null,
    rarity: "RARE",
    weight: 13,
    value: 45,
    armor: {
      baseArmorId: 3,
      armorType: "STUDDED_LEATHER",
      classification: "LIGHT",
      baseAC: 12,
      ability: "DEX",
      maxAbilityBonus: null,
      flatBonus: 1,
      strRequirement: null,
      stealthDisadvantage: false,
    },
    ...overrides,
  });
}

export function makeWeaponItem(overrides: Partial<CatalogItemDTO> = {}): CatalogItemDTO {
  return makeItem({
    id: 414,
    name: "Ember Longsword",
    category: "WEAPON",
    itemType: null,
    rarity: "RARE",
    weight: 3,
    value: 15,
    isAttunable: true,
    weapon: {
      baseWeaponId: 22,
      weaponType: "LONGSWORD",
      martial: true,
      ranged: false,
      attackAbility: "STR",
      attackModifier: 1,
      properties: ["VERSATILE"],
      normalRange: null,
      longRange: null,
      versatileDie: "D10",
      versatileAmount: 1,
      damages: [
        { die: "D8", amount: 1, baseDamage: 1, damageType: "SLASHING" },
        { die: "D6", amount: 1, baseDamage: null, damageType: "FIRE" },
      ],
      mastery: "VEX",
    },
    actions: [
      makeAction({
        id: 900,
        name: "Ember Longsword",
        isAttack: true,
        description: "Ember Longsword",
        mainAbility: "STR",
        range: 5,
        damages: [
          { id: 1201, die: "D8", amount: 1, baseDamage: 1, damageType: "SLASHING" },
          { id: 1202, die: "D6", amount: 1, baseDamage: null, damageType: "FIRE" },
        ],
        attackModifier: 1,
        weaponAttack: true,
      }),
    ],
    ...overrides,
  });
}

export function makeBaseArmor(overrides: Partial<BaseArmorDTO> = {}): BaseArmorDTO {
  return {
    id: 4,
    armorType: "HIDE",
    name: "Hide",
    classification: "MEDIUM",
    baseAC: 12,
    ability: "DEX",
    maxAbilityBonus: 2,
    flatBonus: 0,
    strRequirement: null,
    stealthDisadvantage: false,
    weight: 12,
    value: 10,
    ...overrides,
  };
}

export function makeBaseWeapon(overrides: Partial<BaseWeaponDTO> = {}): BaseWeaponDTO {
  return {
    id: 2,
    weaponType: "DAGGER",
    name: "Dagger",
    martial: false,
    ranged: false,
    damage: { die: "D4", amount: 1, baseDamage: null, damageType: "PIERCING" },
    properties: ["FINESSE", "LIGHT", "THROWN"],
    normalRange: 20,
    longRange: 60,
    versatileDie: null,
    versatileAmount: null,
    weight: 1,
    value: 2,
    mastery: "NICK",
    ...overrides,
  };
}

export function makeEntry(overrides: Partial<InventoryItemDTO> = {}): InventoryItemDTO {
  return {
    id: 30,
    campaignId: 1,
    userId: 5,
    catalogItem: makeItem(),
    quantity: 1,
    characterId: 7,
    attuned: false,
    ...overrides,
  };
}

// An axios error carrying the BE's {"message": "..."} body, so
// getErrorMessage() picks the message up like it would in production.
export function apiError(message: string, status = 400): AxiosError {
  const response = {
    data: { message },
    status,
    statusText: "",
    headers: {},
    config: {},
  } as unknown as AxiosResponse;
  return new AxiosError(message, String(status), undefined, undefined, response);
}
