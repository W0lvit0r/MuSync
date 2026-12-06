import { describe, it, expect } from "vitest";
import {
  bucketConditions,
  canApply,
  canUnapply,
  conditionLabel,
  definitionsByCondition,
  disabledReason,
} from "./conditionsUtils";
import { CharacterConditionDTO, Conditions } from "@/types/CharacterSheetTypes";

function row(
  condition: Conditions,
  overrides: Partial<CharacterConditionDTO> = {},
): CharacterConditionDTO {
  return {
    condition,
    applied: false,
    source: null,
    sourceFeatureId: null,
    sourceFeatureName: null,
    sourceClassName: null,
    immune: false,
    immuneSource: null,
    ...overrides,
  };
}

const definitions = definitionsByCondition([
  { condition: "BLINDED", label: "Blinded", description: "Can't see." },
  { condition: "PRONE", label: "Prone", description: "On the ground." },
  { condition: "CHARMED", label: "Charmed", description: "Beguiled." },
]);

describe("conditionLabel", () => {
  it("uses the backend label when one exists", () => {
    expect(conditionLabel("BLINDED", definitions)).toBe("Blinded");
  });

  it("falls back to a prettified constant when definitions are missing", () => {
    expect(conditionLabel("RESTRAINED", definitions)).toBe("Restrained");
    expect(conditionLabel("BLINDED", undefined)).toBe("Blinded");
  });
});

describe("bucketConditions", () => {
  it("splits on applied and sorts each section alphabetically by label", () => {
    const rows = [
      row("PRONE", { applied: true, source: "MANUAL" }),
      row("BLINDED", { applied: true, source: "MANUAL" }),
      row("CHARMED"),
    ];

    const { applied, unapplied } = bucketConditions(rows, definitions);

    expect(applied.map((r) => r.condition)).toEqual(["BLINDED", "PRONE"]);
    expect(unapplied.map((r) => r.condition)).toEqual(["CHARMED"]);
  });

  it("sorts by the displayed label, not the enum constant", () => {
    // Labels deliberately invert the constants' alphabetical order.
    const inverted = definitionsByCondition([
      { condition: "BLINDED", label: "Zephyr", description: "" },
      { condition: "CHARMED", label: "Alpha", description: "" },
    ]);
    const rows = [row("BLINDED"), row("CHARMED")];

    const { unapplied } = bucketConditions(rows, inverted);

    expect(unapplied.map((r) => r.condition)).toEqual(["CHARMED", "BLINDED"]);
  });
});

describe("canApply / canUnapply", () => {
  it("blocks applying an immune condition", () => {
    expect(canApply(row("CHARMED", { immune: true, immuneSource: "DEFENSE" }))).toBe(false);
    expect(canApply(row("CHARMED"))).toBe(true);
  });

  it("blocks unapplying a feature-granted condition", () => {
    const granted = row("FRIGHTENED", {
      applied: true,
      source: "FEATURE",
      sourceFeatureName: "Rage",
      sourceClassName: "Barbarian",
    });
    expect(canUnapply(granted)).toBe(false);
    expect(canUnapply(row("PRONE", { applied: true, source: "MANUAL" }))).toBe(true);
  });

  it("allows unapplying a manually applied condition the character is immune to", () => {
    // The backend does not clear `applied` for an immune condition, so this
    // row is reachable; immunity blocks applying, never removing.
    const stuck = row("FRIGHTENED", {
      applied: true,
      source: "MANUAL",
      immune: true,
      immuneSource: "DEFENSE",
    });
    expect(canUnapply(stuck)).toBe(true);
  });
});

describe("disabledReason", () => {
  it("distinguishes the two immunity sources", () => {
    expect(disabledReason(row("CHARMED", { immune: true, immuneSource: "DEFENSE" })))
      .toBe("Immune — from this character's defenses");
    expect(disabledReason(row("CHARMED", { immune: true, immuneSource: "FEATURE" })))
      .toBe("Immune — from a class feature");
  });

  it("names the feature and class for a feature-granted condition", () => {
    const granted = row("FRIGHTENED", {
      applied: true,
      source: "FEATURE",
      sourceFeatureName: "Rage",
      sourceClassName: "Barbarian",
    });
    expect(disabledReason(granted)).toBe("Granted by Rage (Barbarian)");
  });

  it("returns null when nothing is disabled", () => {
    expect(disabledReason(row("PRONE"))).toBeNull();
  });

  it("reports the feature grant rather than the immunity when both apply", () => {
    // An applied row shows an unapply control, so the grant is the reason
    // the player can see a disabled control at all.
    const both = row("FRIGHTENED", {
      applied: true,
      source: "FEATURE",
      sourceFeatureName: "Rage",
      sourceClassName: "Barbarian",
      immune: true,
      immuneSource: "DEFENSE",
    });
    expect(disabledReason(both)).toBe("Granted by Rage (Barbarian)");
  });

  it("still names the immunity reason for a manually-applied row the control does NOT disable", () => {
    // { applied: true, source: MANUAL, immune: true }: canUnapply is true
    // here (immunity blocks applying, never removing), so this reason is
    // deliberately NOT paired with a disabled control. ConditionsModal is
    // responsible for not rendering it in that case -- this test pins the
    // util's half of that contract so the two don't drift apart silently.
    const stuck = row("FRIGHTENED", {
      applied: true,
      source: "MANUAL",
      immune: true,
      immuneSource: "DEFENSE",
    });
    expect(canUnapply(stuck)).toBe(true);
    expect(disabledReason(stuck)).toBe("Immune — from this character's defenses");
  });
});
