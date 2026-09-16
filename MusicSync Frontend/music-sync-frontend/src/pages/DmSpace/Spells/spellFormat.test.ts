import { describe, it, expect } from "vitest";
import { SpellRequestDTO } from "@/types/SpellsTypes";
import {
  formatAreaOfEffect,
  formatCastingTime,
  formatComponents,
  formatDuration,
  formatRange,
} from "./spellFormat";

function spell(overrides: Partial<SpellRequestDTO> = {}): SpellRequestDTO {
  return {
    name: "Fireball",
    level: 3,
    school: "EVOCATION",
    castingTime: "ACTION",
    castingTimeAmount: 1,
    rangeType: "RANGED",
    rangeFeet: 150,
    areaOfEffectShape: "SPHERE",
    areaOfEffectSize: 20,
    areaOfEffectSize2: null,
    verbalComponent: true,
    somaticComponent: true,
    materialComponent: true,
    materialDescription: "A tiny ball of bat guano and sulfur.",
    concentration: false,
    ritual: false,
    duration: 0,
    durationUnit: "INSTANTANEOUS",
    description: "A bright streak...",
    higherLevelDescription: null,
    ...overrides,
  };
}

describe("spellFormat", () => {
  it("formats casting time with plural units", () => {
    expect(formatCastingTime(spell())).toBe("1 Action");
    expect(formatCastingTime(spell({ castingTime: "BONUS_ACTION" }))).toBe("1 Bonus Action");
    expect(formatCastingTime(spell({ castingTime: "MINUTE", castingTimeAmount: 10 }))).toBe("10 Minutes");
  });

  it("formats range", () => {
    expect(formatRange(spell())).toBe("150 ft");
    expect(formatRange(spell({ rangeType: "SELF", rangeFeet: null }))).toBe("Self");
    expect(formatRange(spell({ rangeType: "UNLIMITED", rangeFeet: null }))).toBe("Unlimited");
  });

  it("formats area of effect, or null when there is none", () => {
    expect(formatAreaOfEffect(spell())).toBe("20-ft Sphere");
    expect(
      formatAreaOfEffect(spell({ areaOfEffectShape: "LINE", areaOfEffectSize: 60, areaOfEffectSize2: 5 })),
    ).toBe("60 × 5-ft Line");
    expect(formatAreaOfEffect(spell({ areaOfEffectShape: "CONE", areaOfEffectSize: null }))).toBe("Cone");
    expect(formatAreaOfEffect(spell({ areaOfEffectShape: "NONE", areaOfEffectSize: null }))).toBeNull();
  });

  it("formats components", () => {
    expect(formatComponents(spell())).toBe("V, S, M (A tiny ball of bat guano and sulfur.)");
    expect(formatComponents(spell({ materialDescription: null }))).toBe("V, S, M");
    expect(
      formatComponents(spell({ verbalComponent: false, somaticComponent: false, materialComponent: false })),
    ).toBe("None");
  });

  it("formats duration", () => {
    expect(formatDuration(spell())).toBe("Instantaneous");
    expect(formatDuration(spell({ durationUnit: "UNTIL_DISPELLED" }))).toBe("Until dispelled");
    expect(formatDuration(spell({ duration: 8, durationUnit: "HOUR" }))).toBe("8 Hours");
    expect(formatDuration(spell({ duration: 1, durationUnit: "MINUTE", concentration: true }))).toBe(
      "Concentration, up to 1 Minute",
    );
    expect(
      formatDuration(spell({ durationUnit: "UNTIL_DISPELLED", concentration: true })),
    ).toBe("Until dispelled (concentration)");
  });
});
