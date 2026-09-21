import { describe, expect, it } from "vitest";
import { fillDown, sortRowsByLevel } from "./upcastUtils";

describe("fillDown", () => {
  // The DM enters "Fireball: +1d6 per level from 4 to 9" and gets the six
  // rows they would otherwise type by hand.
  it("generates one row per level with an increasing die amount", () => {
    const rows = fillDown({
      fromLevel: 4,
      toLevel: 9,
      startDieAmount: 9,
      dieAmountStep: 1,
      interval: 1,
      dieType: "D6",
    });

    expect(rows).toHaveLength(6);
    expect(rows[0]).toMatchObject({ level: 4, dieAmount: 9, dieType: "D6" });
    expect(rows[5]).toMatchObject({ level: 9, dieAmount: 14 });
  });

  it("respects an interval greater than one", () => {
    const rows = fillDown({
      fromLevel: 1,
      toLevel: 9,
      startDieAmount: 1,
      dieAmountStep: 1,
      interval: 2,
      dieType: "D8",
    });

    expect(rows.map((r) => r.level)).toEqual([1, 3, 5, 7, 9]);
    expect(rows.map((r) => r.dieAmount)).toEqual([1, 2, 3, 4, 5]);
  });

  // Every column the DM did not ask to fill must stay null, or the
  // generated rows would blank out the spell's other values.
  it("leaves untouched columns null", () => {
    const [row] = fillDown({
      fromLevel: 2,
      toLevel: 2,
      startDieAmount: 1,
      dieAmountStep: 1,
      interval: 1,
      dieType: "D6",
    });

    expect(row.flatDamage).toBeNull();
    expect(row.targetCount).toBeNull();
    expect(row.duration).toBeNull();
    expect(row.concentration).toBeNull();
  });

  it("can fill a target count instead of damage", () => {
    const rows = fillDown({
      fromLevel: 2,
      toLevel: 4,
      startTargetCount: 2,
      targetCountStep: 1,
      interval: 1,
    });

    expect(rows.map((r) => r.targetCount)).toEqual([2, 3, 4]);
    expect(rows[0].dieAmount).toBeNull();
  });

  it("returns nothing when the range is inverted", () => {
    expect(fillDown({ fromLevel: 9, toLevel: 4, startDieAmount: 1, dieAmountStep: 1, interval: 1 })).toEqual([]);
  });

  // A row can carry forward the die amount and change only the die type
  // (d6 becoming d8 at some level) -- dieType must not be gated on
  // startDieAmount being set too.
  it("fills the die type on its own, independent of startDieAmount", () => {
    const rows = fillDown({ fromLevel: 5, toLevel: 5, interval: 1, dieType: "D8" });

    expect(rows).toHaveLength(1);
    expect(rows[0].dieType).toBe("D8");
    expect(rows[0].dieAmount).toBeNull();
  });

  // The reverse must also hold: filling a die amount without a die type
  // must not invent a die type from somewhere.
  it("leaves die type null when only the die amount is filled", () => {
    const rows = fillDown({ fromLevel: 5, toLevel: 5, startDieAmount: 3, dieAmountStep: 1, interval: 1 });

    expect(rows[0].dieAmount).toBe(3);
    expect(rows[0].dieType).toBeNull();
  });
});

describe("sortRowsByLevel", () => {
  it("orders rows ascending by level without mutating the input", () => {
    const input = [
      { level: 9, dieAmount: 14 },
      { level: 4, dieAmount: 9 },
    ] as never[];

    expect(sortRowsByLevel(input).map((r) => r.level)).toEqual([4, 9]);
    expect(input.map((r: { level: number }) => r.level)).toEqual([9, 4]);
  });
});
