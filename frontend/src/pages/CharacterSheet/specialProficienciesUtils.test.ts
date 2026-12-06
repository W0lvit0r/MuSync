import { describe, it, expect } from "vitest";
import { proficiencyLabel, sortedProficiencyLabels } from "./specialProficienciesUtils";

// MUSYNC-251. The character payload carries enum constants only
// (HEAVY_ARMOR); MUSYNC-250's /proficiencies/labels endpoint supplies the
// readable names. These are the rules for turning one into the other.
describe("proficiencyLabel", () => {
  it("uses the display name the backend supplied", () => {
    expect(proficiencyLabel("CROSSBOW_LIGHT", { CROSSBOW_LIGHT: "Crossbow, Light" })).toBe(
      "Crossbow, Light",
    );
  });

  // The enums grow ahead of any client -- ToolProficiency gained
  // HERBALISM_KIT after the original list shipped. A constant the labels
  // response doesn't cover must still read as something, never blank.
  it("prettifies a constant the labels response does not cover", () => {
    expect(proficiencyLabel("WAR_PICK", {})).toBe("War Pick");
  });

  it("prettifies when the labels response is missing entirely", () => {
    expect(proficiencyLabel("HEAVY_ARMOR", undefined)).toBe("Heavy Armor");
  });

  // Exactly the case the fallback cannot get right, which is why the
  // backend owns the real names: a naive prettify yields "Crossbow Light",
  // not "Crossbow, Light". Pinned so nobody "simplifies" the endpoint away.
  it("cannot reproduce punctuation, so a supplied label always wins", () => {
    expect(proficiencyLabel("CROSSBOW_LIGHT", {})).toBe("Crossbow Light");
    expect(proficiencyLabel("ALCHEMISTS_SUPPLIES", {})).toBe("Alchemists Supplies");
  });
});

describe("sortedProficiencyLabels", () => {
  // The backend fields are Sets, so array order off the wire is arbitrary
  // and may differ between loads. Without this the window looks reshuffled.
  it("sorts alphabetically by display name, not by constant", () => {
    const labels = {
      MARTIAL_WEAPONS: "Martial Weapons",
      BATTLEAXE: "Battleaxe",
      WHIP: "Whip",
    };

    expect(sortedProficiencyLabels(["WHIP", "MARTIAL_WEAPONS", "BATTLEAXE"], labels)).toEqual([
      "Battleaxe",
      "Martial Weapons",
      "Whip",
    ]);
  });

  it("returns an empty list for a category the character has nothing in", () => {
    expect(sortedProficiencyLabels([], { HEAVY_ARMOR: "Heavy Armor" })).toEqual([]);
  });

  it("sorts fallback names in with the supplied ones", () => {
    expect(sortedProficiencyLabels(["WAR_PICK", "BATTLEAXE"], { BATTLEAXE: "Battleaxe" })).toEqual([
      "Battleaxe",
      "War Pick",
    ]);
  });
});
