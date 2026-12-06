import { describe, it, expect } from "vitest";
import { buildUpdateClassPayload, ClassRulesDraft } from "./classDetailUtils";

function draft(overrides: Partial<ClassRulesDraft> = {}): ClassRulesDraft {
  return {
    casterProgression: null,
    hitDie: null,
    mainAbilities: [],
    savingThrowProficiencies: [],
    spellcastingAbility: null,
    ...overrides,
  };
}

describe("buildUpdateClassPayload", () => {
  it("sends only the name when the editor hasn't been touched, preserving unset values", () => {
    // The backend leaves every omitted rules field unchanged -- an untouched
    // editor must rely on that, never send the NONE the select displays.
    expect(buildUpdateClassPayload("Barbarian", draft(), false)).toEqual({
      name: "Barbarian",
    });
  });

  it("sends only the name when untouched even if the class already has rules", () => {
    expect(
      buildUpdateClassPayload(
        "Wizard",
        draft({ casterProgression: "FULL", hitDie: "D6", mainAbilities: ["INT"] }),
        false,
      ),
    ).toEqual({ name: "Wizard" });
  });

  it("sends every rules field once the editor has been touched", () => {
    expect(
      buildUpdateClassPayload(
        "Barbarian",
        draft({ casterProgression: "NONE", hitDie: "D12", mainAbilities: ["STR", "CON"] }),
        true,
      ),
    ).toEqual({
      name: "Barbarian",
      casterProgression: "NONE",
      hitDie: "D12",
      mainAbilities: ["STR", "CON"],
      savingThrowProficiencies: [],
    });
  });

  it("sends saving throws, and spellcastingAbility only when set, once touched", () => {
    expect(
      buildUpdateClassPayload(
        "Cleric",
        draft({
          casterProgression: "FULL",
          savingThrowProficiencies: ["WIS", "CHA"],
          spellcastingAbility: "WIS",
        }),
        true,
      ),
    ).toEqual({
      name: "Cleric",
      casterProgression: "FULL",
      mainAbilities: [],
      savingThrowProficiencies: ["WIS", "CHA"],
      spellcastingAbility: "WIS",
    });
  });

  it("omits hitDie when it is still unset, since the backend cannot clear it", () => {
    const payload = buildUpdateClassPayload(
      "Blood Hunter",
      draft({ casterProgression: "HALF", mainAbilities: [] }),
      true,
    );
    expect(payload).toEqual({
      name: "Blood Hunter",
      casterProgression: "HALF",
      mainAbilities: [],
      savingThrowProficiencies: [],
    });
    expect("hitDie" in payload).toBe(false);
  });
});
