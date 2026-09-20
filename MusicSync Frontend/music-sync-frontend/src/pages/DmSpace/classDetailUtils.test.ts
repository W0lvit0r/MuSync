import { describe, it, expect } from "vitest";
import { buildUpdateClassPayload } from "./classDetailUtils";

describe("buildUpdateClassPayload", () => {
  it("omits casterProgression when the dropdown hasn't been touched, preserving an unset value", () => {
    // A class loaded with casterProgression: null means no DM has ever set
    // it. The backend leaves the stored value unchanged when the field is
    // omitted from the request -- an untouched dropdown must rely on that,
    // never send an explicit NONE just because that's what the select shows.
    expect(buildUpdateClassPayload("Barbarian", null, false)).toEqual({
      name: "Barbarian",
    });
  });

  it("omits casterProgression when untouched even if the class already has a progression", () => {
    expect(buildUpdateClassPayload("Wizard", "FULL", false)).toEqual({
      name: "Wizard",
    });
  });

  it("sends the selected progression once the dropdown has been touched", () => {
    expect(buildUpdateClassPayload("Barbarian", "FULL", true)).toEqual({
      name: "Barbarian",
      casterProgression: "FULL",
    });
  });

  it("sends an explicit NONE when the DM deliberately picks non-caster", () => {
    expect(buildUpdateClassPayload("Barbarian", "NONE", true)).toEqual({
      name: "Barbarian",
      casterProgression: "NONE",
    });
  });

  it("always includes the class's current name", () => {
    expect(buildUpdateClassPayload("Eldritch Knight", "THIRD", true).name).toBe(
      "Eldritch Knight",
    );
  });
});
