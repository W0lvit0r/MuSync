import { describe, it, expect } from "vitest";
import { validatePickCounts } from "./ClassesTypes";

describe("validatePickCounts", () => {
  it("accepts a valid step table", () => {
    expect(
      validatePickCounts(
        [
          { level: 3, picks: 2 },
          { level: 5, picks: 3 },
          { level: 9, picks: 4 },
        ],
        3,
      ),
    ).toBeNull();
  });

  it("requires at least one row", () => {
    expect(validatePickCounts([], 3)).toBe("Add at least one row.");
  });

  it("pins the first row to the feature level", () => {
    expect(validatePickCounts([{ level: 4, picks: 1 }], 3)).toBe(
      "The first row must be at level 3.",
    );
  });

  it("requires levels to go up", () => {
    expect(
      validatePickCounts(
        [
          { level: 3, picks: 1 },
          { level: 3, picks: 2 },
        ],
        3,
      ),
    ).toBe("Levels must go up from row to row.");
  });

  it("keeps levels between 1 and 20", () => {
    expect(
      validatePickCounts(
        [
          { level: 19, picks: 1 },
          { level: 21, picks: 1 },
        ],
        19,
      ),
    ).toBe("Levels must be between 1 and 20.");
  });

  it("requires at least one pick", () => {
    expect(validatePickCounts([{ level: 3, picks: 0 }], 3)).toBe("Picks must be at least 1.");
  });

  it("refuses picks going down", () => {
    expect(
      validatePickCounts(
        [
          { level: 3, picks: 2 },
          { level: 5, picks: 1 },
        ],
        3,
      ),
    ).toBe("Picks can't go down at a higher level.");
  });
});
