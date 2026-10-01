import { describe, it, expect } from "vitest";
import {
  MISSING_VALUE,
  formatOptionalModifier,
  formatOptionalValue,
  modifiedValue,
  breakdownTitle,
} from "./modifiedValueUtils";
import { ModifiedValueDTO } from "@/types/CharacterSheetTypes";

function modified(
  value: number,
  modifications: ModifiedValueDTO["modifications"] = [],
): ModifiedValueDTO {
  return { value, modifications };
}

describe("modifiedValue", () => {
  it("unwraps the calculated value", () => {
    expect(modifiedValue(modified(18))).toBe(18);
  });

  it("unwraps a zero value rather than treating it as missing", () => {
    expect(modifiedValue(modified(0))).toBe(0);
  });

  it("returns null when the field was never imported", () => {
    expect(modifiedValue(null)).toBeNull();
  });
});

describe("formatOptionalModifier", () => {
  it("signs a positive calculated modifier", () => {
    expect(formatOptionalModifier(modified(7))).toBe("+7");
  });

  it("signs a zero calculated modifier as '+0'", () => {
    expect(formatOptionalModifier(modified(0))).toBe("+0");
  });

  it("leaves a negative calculated modifier's own sign", () => {
    expect(formatOptionalModifier(modified(-1))).toBe("-1");
  });

  it("shows the missing-value placeholder for a never-imported field", () => {
    expect(formatOptionalModifier(null)).toBe(MISSING_VALUE);
  });
});

describe("formatOptionalValue", () => {
  it("renders a calculated value unsigned", () => {
    expect(formatOptionalValue(modified(16))).toBe("16");
  });

  it("renders a zero value as '0', not as missing", () => {
    expect(formatOptionalValue(modified(0))).toBe("0");
  });

  it("shows the missing-value placeholder for a never-imported field", () => {
    expect(formatOptionalValue(null)).toBe(MISSING_VALUE);
  });
});

describe("breakdownTitle", () => {
  it("is undefined without modifications", () => {
    expect(breakdownTitle(modified(12))).toBeUndefined();
    expect(breakdownTitle(null)).toBeUndefined();
  });

  it("lists every modification on its own line", () => {
    expect(
      breakdownTitle(
        modified(15, [
          { type: "SET_BASE", origin: "PASSIVE", value: 10, label: "Unarmored Defense base" },
          { type: "BONUS", origin: "PASSIVE", value: 3, label: "CON" },
          { type: "BONUS", origin: "MANUAL", value: -1, label: "Imported adjustment" },
        ]),
      ),
    ).toBe(
      "= 10 Unarmored Defense base (base)\n+3 CON\n-1 Imported adjustment · manual",
    );
  });
});
