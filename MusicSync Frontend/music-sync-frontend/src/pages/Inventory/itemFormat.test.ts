import { describe, it, expect } from "vitest";
import {
  formatActionRange,
  formatArmorSummary,
  formatAttackDetails,
  formatDamage,
  formatDamages,
  formatGp,
  formatModifier,
  formatRange,
  formatVersatile,
  formatWeaponSummary,
  formatWeight,
  itemKindLabel,
  weaponGroupLabel,
} from "./itemFormat";
import { makeAction, makeArmorItem, makeItem, makeWeaponItem } from "@/test/itemFixtures";
import { ArmorStatsDTO, WeaponStatsDTO } from "@/types/InventoryTypes";

const armor = makeArmorItem().armor as ArmorStatsDTO;
const weapon = makeWeaponItem().weapon as WeaponStatsDTO;
const dagger: WeaponStatsDTO = {
  ...weapon,
  weaponType: "DAGGER",
  martial: false,
  properties: ["FINESSE", "LIGHT", "THROWN"],
  normalRange: 20,
  longRange: 60,
  versatileDie: null,
  versatileAmount: null,
  damages: [{ die: "D4", amount: 1, baseDamage: null, damageType: "PIERCING" }],
};

describe("itemFormat", () => {
  it("formats gp and weight, dropping trailing zeros", () => {
    expect(formatGp(15)).toBe("15 gp");
    expect(formatGp(0.01)).toBe("0.01 gp");
    expect(formatGp(12.5)).toBe("12.5 gp");
    expect(formatGp(null)).toBeNull();
    expect(formatWeight(3)).toBe("3 lb");
    expect(formatWeight(null)).toBeNull();
  });

  it("formats modifiers with a sign", () => {
    expect(formatModifier(1)).toBe("+1");
    expect(formatModifier(0)).toBe("+0");
    expect(formatModifier(-2)).toBe("-2");
  });

  it("formats damages", () => {
    expect(formatDamage({ die: "D8", amount: 1, baseDamage: 1, damageType: "SLASHING" })).toBe("1d8 + 1 slashing");
    expect(formatDamage({ die: "NONE", amount: 0, baseDamage: 1, damageType: "PIERCING" })).toBe("1 piercing");
    expect(formatDamage({ die: "D6", amount: 2, baseDamage: -1, damageType: "FIRE" })).toBe("2d6 - 1 fire");
    expect(formatDamages(weapon.damages)).toBe("1d8 + 1 slashing + 1d6 fire");
    expect(formatDamages([])).toBe("no damage");
  });

  it("formats ranges", () => {
    expect(formatRange(20, 60)).toBe("20/60 ft");
    expect(formatRange(30, null)).toBe("30 ft");
    expect(formatRange(null, null)).toBeNull();
  });

  it("summarizes armor", () => {
    expect(formatArmorSummary(armor)).toBe("AC 12 + 1 + DEX");
    expect(
      formatArmorSummary({ ...armor, flatBonus: 0, baseAC: 12, maxAbilityBonus: 2, stealthDisadvantage: true }),
    ).toBe("AC 12 + DEX (max 2) · Stealth disadvantage");
    expect(
      formatArmorSummary({ ...armor, flatBonus: 0, baseAC: 16, ability: null, strRequirement: 13 }),
    ).toBe("AC 16 · STR 13");
  });

  it("summarizes weapons without repeating the Versatile property", () => {
    expect(formatWeaponSummary(weapon)).toBe("1d8 + 1 slashing + 1d6 fire · Versatile (1d10)");
    expect(formatWeaponSummary(dagger)).toBe("1d4 piercing · Finesse, Light, Thrown · Range 20/60 ft");
    expect(formatVersatile(dagger)).toBeNull();
  });

  it("adds the throwing range to a thrown melee weapon's attack range", () => {
    const attack = makeAction({ isAttack: true, range: 5, mainAbility: "DEX" });
    expect(formatActionRange(attack, dagger)).toBe("5 ft · thrown 20/60 ft");
    expect(formatActionRange(attack, weapon)).toBe("5 ft");
    expect(formatActionRange(attack)).toBe("5 ft");
  });

  it("describes an attack", () => {
    const attack = makeWeaponItem().actions[0];
    expect(formatAttackDetails(attack, weapon)).toBe("STR +1 · 5 ft · 1d8 + 1 slashing + 1d6 fire");
    const timed = makeAction({
      isAttack: true, mainAbility: "DEX", range: 30, durationAmount: 1,
      durationUnit: "ROUNDS", damages: [], attackModifier: null,
    });
    expect(formatAttackDetails(timed)).toBe("DEX · 30 ft · no damage · 1 rounds");
  });

  it("labels item kinds and weapon groups", () => {
    expect(itemKindLabel(makeItem())).toBe("General · Gear");
    expect(itemKindLabel(makeArmorItem())).toBe("Armor · Studded Leather · Light");
    expect(itemKindLabel(makeWeaponItem())).toBe("Weapon · Longsword · Martial melee");
    expect(weaponGroupLabel(false, true)).toBe("Simple ranged");
  });
});
