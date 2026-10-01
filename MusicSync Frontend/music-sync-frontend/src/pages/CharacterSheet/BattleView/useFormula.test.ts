import { describe, expect, it } from "vitest";
import { Ability, ClassDTO } from "@/types/CharacterSheetTypes";
import { Die, RegainAt, UseRowDTO } from "@/types/ClassesTypes";
import {
  formatUsesFormula,
  levelBasisFor,
  resolveMaxUses,
  resolveScaledDamage,
  UsesFormulaFields,
} from "./useFormula";

// Ability modifier stub: only CHA is exercised across these cases, plus a
// couple of arbitrary abilities for levelBasisFor's Pick<...> shape.
function abilityModifier(bonus: Record<Ability, number>) {
  return (a: Ability) => bonus[a];
}

type FieldsOverrides = Partial<UsesFormulaFields> & { regainAt?: RegainAt | null };

function fields(overrides: FieldsOverrides = {}): UsesFormulaFields & { regainAt?: RegainAt | null } {
  return {
    usesSource: undefined,
    usesFlat: undefined,
    usesAbility: undefined,
    usesPerLevelMultiplier: undefined,
    useRows: undefined,
    ...overrides,
  };
}

describe("resolveMaxUses", () => {
  it("FLAT returns usesFlat", () => {
    const result = resolveMaxUses(
      fields({ usesSource: "FLAT", usesFlat: 2 }),
      1,
      abilityModifier({ STR: 0, DEX: 0, CON: 0, INT: 0, WIS: 0, CHA: 0 }),
    );
    expect(result).toBe(2);
  });

  it("ABILITY_MODIFIER returns the raw modifier when it clears the floor", () => {
    const result = resolveMaxUses(
      fields({ usesSource: "ABILITY_MODIFIER", usesAbility: "CHA" }),
      1,
      abilityModifier({ STR: 0, DEX: 0, CON: 0, INT: 0, WIS: 0, CHA: 3 }),
    );
    expect(result).toBe(3);
  });

  it("ABILITY_MODIFIER clamps a negative modifier to 1", () => {
    const result = resolveMaxUses(
      fields({ usesSource: "ABILITY_MODIFIER", usesAbility: "CHA" }),
      1,
      abilityModifier({ STR: 0, DEX: 0, CON: 0, INT: 0, WIS: 0, CHA: -1 }),
    );
    expect(result).toBe(1);
  });

  it("ABILITY_MODIFIER adds a flat bonus (Divine Sense: +1 flat)", () => {
    const result = resolveMaxUses(
      fields({ usesSource: "ABILITY_MODIFIER", usesAbility: "CHA", usesFlat: 1 }),
      1,
      abilityModifier({ STR: 0, DEX: 0, CON: 0, INT: 0, WIS: 0, CHA: 2 }),
    );
    expect(result).toBe(3);
  });

  it("PER_LEVEL multiplies by the level basis (Ki x1 at level 7)", () => {
    const result = resolveMaxUses(
      fields({ usesSource: "PER_LEVEL", usesPerLevelMultiplier: 1 }),
      7,
      abilityModifier({ STR: 0, DEX: 0, CON: 0, INT: 0, WIS: 0, CHA: 0 }),
    );
    expect(result).toBe(7);
  });

  it("PER_LEVEL multiplies by the level basis (Lay on Hands x5 at level 3)", () => {
    const result = resolveMaxUses(
      fields({ usesSource: "PER_LEVEL", usesPerLevelMultiplier: 5 }),
      3,
      abilityModifier({ STR: 0, DEX: 0, CON: 0, INT: 0, WIS: 0, CHA: 0 }),
    );
    expect(result).toBe(15);
  });

  describe("useRows carry-forward (Rage)", () => {
    const rageRows: UseRowDTO[] = [
      { level: 1, maxUses: 2 },
      { level: 3, maxUses: 3 },
      { level: 6, maxUses: 4 },
      { level: 17, maxUses: 6 },
      { level: 20, maxUses: null },
    ];
    const mod = abilityModifier({ STR: 0, DEX: 0, CON: 0, INT: 0, WIS: 0, CHA: 0 });

    it.each([
      [1, 2],
      [4, 3],
      [6, 4],
      [19, 6],
      [20, null],
    ])("level basis %i resolves to %s", (levelBasis, expected) => {
      const result = resolveMaxUses(fields({ useRows: rageRows }), levelBasis, mod);
      expect(result).toBe(expected);
    });

    it("falls back to the formula when no row's level is <= the basis", () => {
      const result = resolveMaxUses(
        fields({ useRows: rageRows, usesSource: "FLAT", usesFlat: 99 }),
        0,
        mod,
      );
      expect(result).toBe(99);
    });
  });

  it("returns undefined when the source is undefined and there are no rows", () => {
    const mod = abilityModifier({ STR: 0, DEX: 0, CON: 0, INT: 0, WIS: 0, CHA: 0 });
    const result = resolveMaxUses(fields(), 5, mod);
    expect(result).toBeUndefined();
  });
});

describe("resolveScaledDamage", () => {
  const base = { amount: 1, die: "D6" as Die, flatDamage: null };

  it("Sneak Attack rows resolve to 3d6 at level 5", () => {
    const rows = [
      { classLevel: 1, amount: 1, die: "D6" as Die, flatDamage: null },
      { classLevel: 3, amount: 2, die: null, flatDamage: null },
      { classLevel: 5, amount: 3, die: null, flatDamage: null },
      { classLevel: 7, amount: 4, die: null, flatDamage: null },
    ];
    const result = resolveScaledDamage(base, rows, 5);
    expect(result).toEqual({ amount: 3, die: "D6", flatDamage: null });
  });

  it("carries each column independently -- a row that only changes the die keeps the previous amount", () => {
    const rows = [
      { classLevel: 1, amount: 2, die: "D6" as Die, flatDamage: null },
      { classLevel: 5, amount: null, die: "D8" as Die, flatDamage: null },
    ];
    const result = resolveScaledDamage(base, rows, 5);
    expect(result).toEqual({ amount: 2, die: "D8", flatDamage: null });
  });

  it("returns the base when the level basis is 1 and no row applies yet", () => {
    const rows = [{ classLevel: 5, amount: 3, die: "D8" as Die, flatDamage: null }];
    const result = resolveScaledDamage(base, rows, 1);
    expect(result).toEqual(base);
  });

  it("carries flatDamage independently too", () => {
    const rows = [
      { classLevel: 1, amount: null, die: null, flatDamage: 2 },
      { classLevel: 4, amount: 5, die: null, flatDamage: null },
    ];
    const result = resolveScaledDamage(
      { amount: 1, die: "D4" as Die, flatDamage: null },
      rows,
      4,
    );
    expect(result).toEqual({ amount: 5, die: "D4", flatDamage: 2 });
  });
});

describe("levelBasisFor", () => {
  const classes: ClassDTO[] = [
    { id: 10, classId: 1, className: "Barbarian", hitDie: "D12", level: 6, firstClass: false, spellcasting: [] },
    { id: 11, classId: 2, className: "Cleric", hitDie: "D8", level: 3, firstClass: false, spellcasting: [] },
  ];

  it("FEATURE row with classEntryId resolves to that class entry's level", () => {
    const result = levelBasisFor({ classEntryId: 10, sourceType: "FEATURE" }, classes, 9);
    expect(result).toBe(6);
  });

  it("a different classEntryId resolves to its own entry's level", () => {
    const result = levelBasisFor({ classEntryId: 11, sourceType: "FEATURE" }, classes, 9);
    expect(result).toBe(3);
  });

  it("species-granted row (no classEntryId) resolves to total character level", () => {
    const result = levelBasisFor({ classEntryId: null, sourceType: "FEATURE" }, classes, 9);
    expect(result).toBe(9);
  });

  it("feat-granted row (no classEntryId) resolves to total character level", () => {
    const result = levelBasisFor({ classEntryId: null, sourceType: "FEATURE" }, classes, 9);
    expect(result).toBe(9);
  });

  it("ITEM row (no classEntryId) resolves to total character level", () => {
    const result = levelBasisFor({ classEntryId: null, sourceType: "ITEM" }, classes, 9);
    expect(result).toBe(9);
  });

  it("a dangling classEntryId (no matching class entry) falls back to total character level", () => {
    const result = levelBasisFor({ classEntryId: 999, sourceType: "FEATURE" }, classes, 9);
    expect(result).toBe(9);
  });
});

describe("formatUsesFormula", () => {
  it("formats FLAT as a pluralized use count", () => {
    expect(formatUsesFormula(fields({ usesSource: "FLAT", usesFlat: 2 }))).toBe("2 uses");
  });

  it("formats FLAT singular as '1 use'", () => {
    expect(formatUsesFormula(fields({ usesSource: "FLAT", usesFlat: 1 }))).toBe("1 use");
  });

  it("formats ABILITY_MODIFIER with no bonus", () => {
    expect(formatUsesFormula(fields({ usesSource: "ABILITY_MODIFIER", usesAbility: "CHA" }))).toBe(
      "CHA mod",
    );
  });

  it("formats ABILITY_MODIFIER with a flat bonus", () => {
    expect(
      formatUsesFormula(
        fields({ usesSource: "ABILITY_MODIFIER", usesAbility: "CHA", usesFlat: 1 }),
      ),
    ).toBe("CHA mod (+1)");
  });

  it("formats ABILITY_MODIFIER with a negative flat bonus without double-signing", () => {
    expect(
      formatUsesFormula(
        fields({ usesSource: "ABILITY_MODIFIER", usesAbility: "CHA", usesFlat: -2 }),
      ),
    ).toBe("CHA mod (-2)");
  });

  it("falls back to 'no uses' when ABILITY_MODIFIER has no ability set", () => {
    expect(
      formatUsesFormula(fields({ usesSource: "ABILITY_MODIFIER", usesFlat: 1 })),
    ).toBe("no uses");
  });

  it("formats PER_LEVEL as a multiplier", () => {
    expect(
      formatUsesFormula(fields({ usesSource: "PER_LEVEL", usesPerLevelMultiplier: 1 })),
    ).toBe("1 × level");
  });

  it("appends a lowercased regain label when regainAt is set", () => {
    expect(
      formatUsesFormula(
        fields({ usesSource: "ABILITY_MODIFIER", usesAbility: "CHA", usesFlat: 1, regainAt: "LONG_REST" as RegainAt }),
      ),
    ).toBe("CHA mod (+1) / long rest");
  });

  it("appends an override-row summary when useRows are present", () => {
    const rageRows: UseRowDTO[] = [
      { level: 1, maxUses: 2 },
      { level: 3, maxUses: 3 },
      { level: 20, maxUses: null },
    ];
    expect(
      formatUsesFormula(
        fields({
          usesSource: "FLAT",
          usesFlat: 2,
          useRows: rageRows,
          regainAt: "LONG_REST" as RegainAt,
        }),
      ),
    ).toBe("2 uses, 2 at 1, 3 at 3, unlimited at 20 / long rest");
  });

  it("falls back to 'no uses' when there is no source and no rows", () => {
    expect(formatUsesFormula(fields())).toBe("no uses");
  });
});
