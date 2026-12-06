import { describe, it, expect } from "vitest";
import { formatSpellLevel, isHomebrew } from "./SpellsTypes";

describe("SpellsTypes helpers", () => {
  it("isHomebrew is true only when the spell belongs to a campaign", () => {
    expect(isHomebrew({ campaignId: 7 })).toBe(true);
    expect(isHomebrew({ campaignId: null })).toBe(false);
  });

  it("formatSpellLevel shows cantrips by name", () => {
    expect(formatSpellLevel(0)).toBe("Cantrip");
    expect(formatSpellLevel(3)).toBe("Lvl 3");
  });
});
