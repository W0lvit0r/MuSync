import { describe, it, expect } from "vitest";
import {
  applyBaseArmor,
  applyBaseWeapon,
  buildCreateRequest,
  buildUpdateRequest,
  emptyItemFormState,
  ItemFormState,
  itemToFormState,
  sectionDiffersFromBase,
  toggleWeaponProperty,
  validateItemForm,
} from "./itemForm";
import {
  makeArmorItem,
  makeBaseArmor,
  makeBaseWeapon,
  makeItem,
  makeWeaponItem,
} from "@/test/itemFixtures";

const hide = makeBaseArmor();
const chainMail = makeBaseArmor({
  id: 10, armorType: "CHAIN_MAIL", name: "Chain Mail", classification: "HEAVY",
  baseAC: 16, ability: null, maxAbilityBonus: null, strRequirement: 13,
  stealthDisadvantage: true, weight: 55, value: 75,
});
const dagger = makeBaseWeapon();
const longbow = makeBaseWeapon({
  id: 36, weaponType: "LONGBOW", name: "Longbow", martial: true, ranged: true,
  damage: { die: "D8", amount: 1, baseDamage: null, damageType: "PIERCING" },
  properties: ["AMMUNITION", "HEAVY", "TWO_HANDED"], normalRange: 150, longRange: 600,
  weight: 2, value: 50,
});
const longsword = makeBaseWeapon({
  id: 22, weaponType: "LONGSWORD", name: "Longsword", martial: true,
  damage: { die: "D8", amount: 1, baseDamage: null, damageType: "SLASHING" },
  properties: ["VERSATILE"], normalRange: null, longRange: null,
  versatileDie: "D10", versatileAmount: 1, weight: 3, value: 15, mastery: "SAP",
});
const net = makeBaseWeapon({
  id: 40, weaponType: "NET", name: "Net", martial: false, ranged: true,
  damage: null, properties: ["SPECIAL", "THROWN"], normalRange: 5, longRange: 15,
  weight: 3, value: 1, mastery: null,
});
const bases = { armors: [hide, chainMail], weapons: [dagger, longbow, longsword, net] };

function general(overrides: Partial<ItemFormState> = {}): ItemFormState {
  return { ...emptyItemFormState(), name: "Rope", ...overrides };
}

describe("base fill", () => {
  it("applyBaseArmor copies the base's section values, weight and value", () => {
    const state = applyBaseArmor({ ...emptyItemFormState(), category: "ARMOR" }, chainMail);
    expect(state.baseArmorId).toBe(10);
    expect(state.armor).toEqual({
      baseAC: "16", ability: "", maxAbilityBonus: "", flatBonus: "0",
      strRequirement: "13", stealthDisadvantage: true,
    });
    expect(state.weight).toBe("55");
    expect(state.value).toBe("75");
  });

  it("applyBaseWeapon picks DEX for ranged or finesse weapons", () => {
    const base: ItemFormState = { ...emptyItemFormState(), category: "WEAPON" };
    expect(applyBaseWeapon(base, dagger).weapon.attackAbility).toBe("DEX");
    expect(applyBaseWeapon(base, longbow).weapon.attackAbility).toBe("DEX");
    expect(applyBaseWeapon(base, longsword).weapon).toEqual({
      attackAbility: "STR", attackModifier: "0", properties: ["VERSATILE"],
      normalRange: "", longRange: "", versatileDie: "D10", versatileAmount: "1",
      damages: [{ die: "D8", amount: "1", baseDamage: "", damageType: "SLASHING" }],
      mastery: "SAP",
    });
  });

  it("weaponFromBase defaults the mastery from the chosen base weapon", () => {
    const base: ItemFormState = { ...emptyItemFormState(), category: "WEAPON" };
    expect(applyBaseWeapon(base, longsword).weapon.mastery).toBe("SAP");
  });

  it("weaponFromBase leaves the mastery empty when the base has none", () => {
    const base: ItemFormState = { ...emptyItemFormState(), category: "WEAPON" };
    expect(applyBaseWeapon(base, net).weapon.mastery).toBe("");
  });

  it("sectionDiffersFromBase is false until the section is edited", () => {
    const empty: ItemFormState = { ...emptyItemFormState(), category: "ARMOR" };
    expect(sectionDiffersFromBase(empty, bases)).toBe(false);
    const filled = applyBaseArmor(empty, hide);
    expect(sectionDiffersFromBase(filled, bases)).toBe(false);
    const edited = { ...filled, armor: { ...filled.armor, flatBonus: "1" } };
    expect(sectionDiffersFromBase(edited, bases)).toBe(true);
  });

  it("toggleWeaponProperty keeps the canonical order", () => {
    expect(toggleWeaponProperty(["THROWN"], "FINESSE", true)).toEqual(["FINESSE", "THROWN"]);
    expect(toggleWeaponProperty(["FINESSE", "THROWN"], "FINESSE", false)).toEqual(["THROWN"]);
  });
});

describe("validateItemForm", () => {
  it("requires a name", () => {
    expect(validateItemForm(general({ name: "  " }))).toBe("Name is required.");
  });

  it("rejects negative or over-precise values", () => {
    expect(validateItemForm(general({ weight: "-1" }))).toBe("Weight must be a non-negative number.");
    expect(validateItemForm(general({ value: "10.555" }))).toBe("Value can have at most 2 decimal places.");
    expect(validateItemForm(general({ value: "100000000" }))).toBe("Value must be less than 100000000.");
    expect(validateItemForm(general({ value: "12.5", weight: "0" }))).toBeNull();
  });

  it("requires a base for armor and weapons", () => {
    expect(validateItemForm(general({ category: "ARMOR" }))).toBe("Pick a base armor.");
    expect(validateItemForm(general({ category: "WEAPON" }))).toBe("Pick a base weapon.");
  });

  it("checks weapon ranges, versatile pairs and damages", () => {
    const sword = applyBaseWeapon(general({ category: "WEAPON" }), longsword);
    expect(validateItemForm({ ...sword, weapon: { ...sword.weapon, longRange: "60" } }))
      .toBe("Long range requires a normal range.");
    expect(validateItemForm({ ...sword, weapon: { ...sword.weapon, normalRange: "30", longRange: "20" } }))
      .toBe("Long range must be at least the normal range.");
    expect(validateItemForm({ ...sword, weapon: { ...sword.weapon, versatileAmount: "" } }))
      .toBe("Versatile die and amount must be set together.");
    expect(validateItemForm({
      ...sword,
      weapon: { ...sword.weapon, damages: [{ ...sword.weapon.damages[0], amount: "-1" }] },
    })).toBe("Damage amount must be a non-negative whole number.");
    expect(validateItemForm({ ...sword, weapon: { ...sword.weapon, attackModifier: "1.5" } }))
      .toBe("Attack modifier must be a whole number.");
    expect(validateItemForm(sword)).toBeNull();
  });

  it("requires base AC for armor and checks the STR requirement", () => {
    const armor = applyBaseArmor(general({ category: "ARMOR" }), hide);
    expect(validateItemForm({ ...armor, armor: { ...armor.armor, baseAC: "" } })).toBe("Base AC is required.");
    expect(validateItemForm({ ...armor, armor: { ...armor.armor, strRequirement: "-2" } }))
      .toBe("STR requirement must be a non-negative whole number.");
    expect(validateItemForm(armor)).toBeNull();
  });
});

describe("buildCreateRequest", () => {
  it("sends every general field that has a value", () => {
    expect(
      buildCreateRequest(
        general({ description: " Hemp ", itemType: "GEAR", value: "1", weight: "10" }),
        bases,
      ),
    ).toEqual({
      name: "Rope", description: "Hemp", category: "GENERAL_ITEM", itemType: "GEAR",
      rarity: "COMMON", isAttunable: false, value: 1, weight: 10,
    });
  });

  it("sends only the base id and changed values for armor", () => {
    const filled = applyBaseArmor(general({ name: "Shadow Hide", category: "ARMOR", rarity: "RARE" }), hide);
    const edited = { ...filled, value: "45", armor: { ...filled.armor, flatBonus: "1" } };
    expect(buildCreateRequest(edited, bases)).toEqual({
      name: "Shadow Hide", category: "ARMOR", rarity: "RARE", isAttunable: false,
      value: 45, armor: { baseArmorId: 4, flatBonus: 1 },
    });
  });

  it("always sends the weapon's attack ability", () => {
    const filled = applyBaseWeapon(general({ name: "Knife", category: "WEAPON" }), dagger);
    expect(buildCreateRequest(filled, bases)).toEqual({
      name: "Knife", category: "WEAPON", rarity: "COMMON", isAttunable: false,
      weapon: { baseWeaponId: 2, attackAbility: "DEX" },
    });
  });

  it("the submitted request carries the mastery, and null when cleared", () => {
    // dagger's base mastery is "NICK", so both edits below differ from it.
    const filled = applyBaseWeapon(general({ name: "Knife", category: "WEAPON" }), dagger);
    const cleared = { ...filled, weapon: { ...filled.weapon, mastery: "" as const } };
    expect(buildCreateRequest(cleared, bases)).toEqual({
      name: "Knife", category: "WEAPON", rarity: "COMMON", isAttunable: false,
      weapon: { baseWeaponId: 2, attackAbility: "DEX", mastery: null },
    });
    const vexed = { ...filled, weapon: { ...filled.weapon, mastery: "VEX" as const } };
    expect(buildCreateRequest(vexed, bases)).toEqual({
      name: "Knife", category: "WEAPON", rarity: "COMMON", isAttunable: false,
      weapon: { baseWeaponId: 2, attackAbility: "DEX", mastery: "VEX" },
    });
  });
});

describe("buildUpdateRequest", () => {
  it("returns an empty body when nothing changed", () => {
    const item = makeWeaponItem();
    expect(buildUpdateRequest(itemToFormState(item), item)).toEqual({});
  });

  it("sends null to clear clearable fields and omits unchanged ones", () => {
    const item = makeItem({ description: "Old", value: 5 });
    const state = { ...itemToFormState(item), description: "", value: "12.5" };
    expect(buildUpdateRequest(state, item)).toEqual({ description: null, value: 12.5 });
  });

  it("sends only changed armor fields, clearing the ability", () => {
    const item = makeArmorItem();
    const state = itemToFormState(item);
    const edited: ItemFormState = { ...state, armor: { ...state.armor, ability: "" } };
    expect(buildUpdateRequest(edited, item)).toEqual({ armor: { ability: null } });
  });

  it("sends whole lists when weapon properties or damages change", () => {
    const item = makeWeaponItem();
    const state = itemToFormState(item);
    const edited: ItemFormState = {
      ...state,
      weapon: {
        ...state.weapon,
        properties: ["FINESSE", "VERSATILE"],
        damages: state.weapon.damages.slice(0, 1),
      },
    };
    expect(buildUpdateRequest(edited, item)).toEqual({
      weapon: {
        properties: ["FINESSE", "VERSATILE"],
        damages: [{ die: "D8", amount: 1, baseDamage: 1, damageType: "SLASHING" }],
      },
    });
  });

  it("sends every section value explicitly when the base changes", () => {
    const item = makeArmorItem();
    const state = applyBaseArmor(itemToFormState(item), chainMail);
    expect(buildUpdateRequest(state, item)).toEqual({
      value: 75,
      weight: 55,
      armor: {
        baseArmorId: 10, baseAC: 16, ability: null, maxAbilityBonus: null,
        flatBonus: 0, strRequirement: 13, stealthDisadvantage: true,
      },
    });
  });

  it("never sends category and sends isAttunable only when it changed", () => {
    const item = makeItem();
    expect(buildUpdateRequest({ ...itemToFormState(item), isAttunable: true }, item))
      .toEqual({ isAttunable: true });
  });
});
