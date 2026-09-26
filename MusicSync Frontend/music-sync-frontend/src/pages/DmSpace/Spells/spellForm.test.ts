import { describe, it, expect } from "vitest";
import {
  EMPTY_SPELL_FORM,
  buildSpellRequest,
  spellFormFromSpell,
  spellFormVisibility,
  validateSpellForm,
} from "./spellForm";
import { makeSpell } from "@/test/spellFixtures";

describe("spellForm", () => {
  it("prefills from a spell, replacing nulls with defaults", () => {
    const form = spellFormFromSpell(
      makeSpell({ rangeType: "SELF", rangeFeet: null, materialDescription: null, higherLevelDescription: null }),
      "edit",
    );

    expect(form.name).toBe("Fireball");
    expect(form.rangeFeet).toBe(EMPTY_SPELL_FORM.rangeFeet);
    expect(form.areaOfEffectSize).toBe(20);
    expect(form.areaOfEffectSize2).toBe(0);
    expect(form.materialDescription).toBe("");
    expect(form.higherLevelDescription).toBe("");
  });

  it("appends the homebrew suffix when copying", () => {
    expect(spellFormFromSpell(makeSpell(), "copy").name).toBe("Fireball (Homebrew)");
  });

  it("derives which conditional fields are visible", () => {
    expect(spellFormVisibility(EMPTY_SPELL_FORM)).toEqual({
      rangeFeet: true,
      areaOfEffectSize: false,
      areaOfEffectSize2: false,
      materialDescription: false,
      duration: false,
    });
    expect(
      spellFormVisibility({
        ...EMPTY_SPELL_FORM,
        rangeType: "TOUCH",
        areaOfEffectShape: "LINE",
        materialComponent: true,
        durationUnit: "MINUTE",
      }),
    ).toEqual({
      rangeFeet: false,
      areaOfEffectSize: true,
      areaOfEffectSize2: true,
      materialDescription: true,
      duration: true,
    });
    expect(spellFormVisibility({ ...EMPTY_SPELL_FORM, areaOfEffectShape: "CONE" }).areaOfEffectSize2).toBe(false);
    expect(spellFormVisibility({ ...EMPTY_SPELL_FORM, durationUnit: "UNTIL_DISPELLED" }).duration).toBe(false);
  });

  it("validates name, level, casting time amount and visible numbers", () => {
    const valid = { ...EMPTY_SPELL_FORM, name: "Zap" };
    expect(validateSpellForm(valid)).toBeNull();
    expect(validateSpellForm({ ...valid, name: "   " })).toBe("Name is required.");
    expect(validateSpellForm({ ...valid, level: 10 })).toBe("Level must be between 0 and 9.");
    expect(validateSpellForm({ ...valid, castingTimeAmount: 0 })).toBe(
      "Casting time amount must be a whole number of at least 1.",
    );
    expect(validateSpellForm({ ...valid, rangeFeet: -5 })).toBe(
      "Distances, sizes and durations must be whole numbers of 0 or more.",
    );
    expect(validateSpellForm({ ...valid, rangeType: "SELF", rangeFeet: -5 })).toBeNull();
    expect(validateSpellForm({ ...valid, durationUnit: "HOUR", duration: 1.5 })).toBe(
      "Distances, sizes and durations must be whole numbers of 0 or more.",
    );
  });

  it("builds a request with hidden fields cleared", () => {
    const request = buildSpellRequest({
      ...EMPTY_SPELL_FORM,
      name: "  Zap  ",
      rangeType: "SELF",
      rangeFeet: 60,
      areaOfEffectShape: "CONE",
      areaOfEffectSize: 15,
      areaOfEffectSize2: 5,
      materialComponent: false,
      materialDescription: "leftover text",
      duration: 10,
      durationUnit: "INSTANTANEOUS",
      description: " Zaps things. ",
      higherLevelDescription: "   ",
    });

    expect(request).toMatchObject({
      name: "Zap",
      rangeType: "SELF",
      rangeFeet: null,
      areaOfEffectShape: "CONE",
      areaOfEffectSize: 15,
      areaOfEffectSize2: null,
      materialDescription: null,
      duration: 0,
      durationUnit: "INSTANTANEOUS",
      description: "Zaps things.",
      higherLevelDescription: null,
    });
  });

  it("keeps visible optional fields", () => {
    const request = buildSpellRequest({
      ...EMPTY_SPELL_FORM,
      name: "Line",
      rangeFeet: 90,
      areaOfEffectShape: "LINE",
      areaOfEffectSize: 60,
      areaOfEffectSize2: 5,
      materialComponent: true,
      materialDescription: " a pearl ",
      duration: 8,
      durationUnit: "HOUR",
      higherLevelDescription: "More.",
    });

    expect(request).toMatchObject({
      rangeFeet: 90,
      areaOfEffectSize: 60,
      areaOfEffectSize2: 5,
      materialDescription: "a pearl",
      duration: 8,
      higherLevelDescription: "More.",
    });
  });

  // Guards against a data-loss regression: buildSpellRequest must never gain
  // an `upcastRows` key. It does not load a spell's existing upcast rows
  // into form state, so sending `upcastRows: []` here would tell the
  // backend "the DM deleted every row" and silently wipe the upcast table
  // on every ordinary spell edit. Only the upcast table editor (Task 6),
  // which does load the rows, is allowed to send that key.
  it("sends exactly its 20 known keys, and never upcastRows", () => {
    const request = buildSpellRequest({ ...EMPTY_SPELL_FORM, name: "Zap" });

    expect(Object.keys(request).sort()).toEqual(
      [
        "name",
        "level",
        "school",
        "castingTime",
        "castingTimeAmount",
        "rangeType",
        "rangeFeet",
        "areaOfEffectShape",
        "areaOfEffectSize",
        "areaOfEffectSize2",
        "verbalComponent",
        "somaticComponent",
        "materialComponent",
        "materialDescription",
        "concentration",
        "ritual",
        "duration",
        "durationUnit",
        "description",
        "higherLevelDescription",
      ].sort(),
    );
    expect(request).not.toHaveProperty("upcastRows");
  });
});
