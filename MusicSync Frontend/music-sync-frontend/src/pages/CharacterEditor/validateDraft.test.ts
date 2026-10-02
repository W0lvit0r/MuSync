import { describe, it, expect } from "vitest";
import { emptyDraft, errorFor, firstErrorTab, TAB_ORDER, validateDraft } from "./validateDraft";
import { buildCatalog, buildCatalogClass, buildValidDraft } from "@/test/characterEditorFixtures";
import type { CharacterDraft, ClassEntryDraft, DraftFieldError } from "@/types/CharacterEditorTypes";

const catalog = buildCatalog();

function validate(draft: CharacterDraft): DraftFieldError[] {
  return validateDraft(draft, catalog);
}

function expectSingle(draft: CharacterDraft, tab: string, field: string, message: string) {
  expect(validate(draft)).toEqual([{ tab, field, message }]);
}

describe("validateDraft", () => {
  it("accepts a valid draft", () => {
    expect(validate(buildValidDraft())).toEqual([]);
  });

  it("requires a name", () => {
    expectSingle(buildValidDraft({ name: "   " }), "GENERAL", "name", "Name is required.");
  });

  it("rejects every general text field over 255 characters", () => {
    const tooLong = "x".repeat(256);
    for (const field of ["name", "age", "faith", "hair", "skin", "eyes", "height", "weight", "gender"] as const) {
      expectSingle(buildValidDraft({ [field]: tooLong }), "GENERAL", field, "Max 255 characters.");
    }
  });

  it("accepts 255 characters and measures the name after trimming", () => {
    expect(validate(buildValidDraft({ name: "x".repeat(255), age: "x".repeat(255) }))).toEqual([]);
    expect(validate(buildValidDraft({ name: "  " + "x".repeat(255) + "  " }))).toEqual([]);
  });

  it("reports a blank name instead of its length", () => {
    expectSingle(buildValidDraft({ name: " ".repeat(300) }), "GENERAL", "name", "Name is required.");
  });

  it("requires at least one class", () => {
    expectSingle(buildValidDraft({ classes: [] }), "CLASS", "classes", "Add at least one class.");
  });

  it("rejects a class that is not in the catalogue", () => {
    expectSingle(
      buildValidDraft({ classes: [{ classId: 99, level: 3, subclassId: null }] }),
      "CLASS", "classes[0].classId", "Unknown class.",
    );
  });

  it("reports a null class entry as an unknown class", () => {
    const draft = buildValidDraft();
    draft.classes = [...draft.classes, null as unknown as ClassEntryDraft];
    expectSingle(draft, "CLASS", "classes[1].classId", "Unknown class.");
  });

  it("accepts a global class that a homebrew class replaces", () => {
    const withReplaced = buildCatalog();
    withReplaced.classes[0] = { ...withReplaced.classes[0], replacedById: 4 };
    withReplaced.classes.push(buildCatalogClass({ id: 4, name: "Fighter (Homebrew)", homebrew: true }));
    expect(validateDraft(buildValidDraft(), withReplaced)).toEqual([]);
  });

  it("puts a repeated class error on the later entry", () => {
    expectSingle(
      buildValidDraft({
        classes: [
          { classId: 1, level: 3, subclassId: null },
          { classId: 1, level: 2, subclassId: null },
        ],
      }),
      "CLASS", "classes[1].classId", "This class is already added.",
    );
  });

  it("rejects a level outside 1-20 or missing", () => {
    expectSingle(
      buildValidDraft({ classes: [{ classId: 1, level: 0, subclassId: null }] }),
      "CLASS", "classes[0].level", "Level must be between 1 and 20.",
    );
    expectSingle(
      buildValidDraft({ classes: [{ classId: 1, level: null as unknown as number, subclassId: null }] }),
      "CLASS", "classes[0].level", "Level must be between 1 and 20.",
    );
  });

  it("rejects a total level over 20 only when every level is valid", () => {
    expectSingle(
      buildValidDraft({
        classes: [
          { classId: 1, level: 15, subclassId: null },
          { classId: 2, level: 6, subclassId: null },
        ],
      }),
      "CLASS", "classes", "Total level can't exceed 20.",
    );
    expect(
      validate(buildValidDraft({
        classes: [
          { classId: 1, level: 20, subclassId: null },
          { classId: 2, level: 21, subclassId: null },
        ],
      })),
    ).toEqual([{ tab: "CLASS", field: "classes[1].level", message: "Level must be between 1 and 20." }]);
  });

  it("rejects a subclass of another class", () => {
    expectSingle(
      buildValidDraft({ classes: [{ classId: 1, level: 3, subclassId: 12 }] }),
      "CLASS", "classes[0].subclassId", "This subclass doesn't belong to the class.",
    );
  });

  it("rejects a subclass below its choice level", () => {
    expectSingle(
      buildValidDraft({ classes: [{ classId: 1, level: 2, subclassId: 11 }] }),
      "CLASS", "classes[0].subclassId", "Subclass is chosen at level 3.",
    );
  });

  it("skips the choice-level check when the level itself is invalid", () => {
    expectSingle(
      buildValidDraft({ classes: [{ classId: 1, level: 0, subclassId: 11 }] }),
      "CLASS", "classes[0].level", "Level must be between 1 and 20.",
    );
  });

  it("rejects a subclass for a class without a subclass choice", () => {
    expectSingle(
      buildValidDraft({ classes: [{ classId: 3, level: 5, subclassId: 11 }] }),
      "CLASS", "classes[0].subclassId", "This class has no subclass choice.",
    );
  });

  it("checks no subclass for an unknown class", () => {
    expectSingle(
      buildValidDraft({ classes: [{ classId: 99, level: 1, subclassId: 11 }] }),
      "CLASS", "classes[0].classId", "Unknown class.",
    );
  });

  it("orders class errors per entry: classId, level, subclassId", () => {
    expect(
      validate(buildValidDraft({
        classes: [
          { classId: 99, level: 0, subclassId: null },
          { classId: 1, level: 2, subclassId: 11 },
        ],
      })).map((e) => e.field),
    ).toEqual(["classes[0].classId", "classes[0].level", "classes[1].subclassId"]);
  });

  it("requires a species", () => {
    expectSingle(buildValidDraft({ speciesId: null }), "SPECIES", "speciesId", "Choose a species.");
  });

  it("rejects a species not in the catalogue", () => {
    expectSingle(buildValidDraft({ speciesId: 99 }), "SPECIES", "speciesId", "Unknown species.");
  });

  it("rejects a parent species", () => {
    expectSingle(buildValidDraft({ speciesId: 20 }), "SPECIES", "speciesId", "Choose a subspecies.");
  });

  it("requires a size for a multi-size species", () => {
    expectSingle(buildValidDraft({ speciesId: 22 }), "SPECIES", "size", "Choose a size.");
    expect(validate(buildValidDraft({ speciesId: 22, size: "SMALL" }))).toEqual([]);
  });

  it("rejects a size the species doesn't allow", () => {
    expectSingle(buildValidDraft({ size: "LARGE" }), "SPECIES", "size", "This species can't be LARGE.");
    expectSingle(buildValidDraft({ speciesId: 22, size: "LARGE" }), "SPECIES", "size", "This species can't be LARGE.");
  });

  it("requires every ability score between 1 and 20", () => {
    const draft = buildValidDraft();
    expectSingle(
      { ...draft, abilities: { ...draft.abilities, CHA: null } },
      "ABILITIES", "abilities.CHA", "Enter a score from 1 to 20.",
    );
    expectSingle(
      { ...draft, abilities: { ...draft.abilities, STR: 21 } },
      "ABILITIES", "abilities.STR", "Enter a score from 1 to 20.",
    );
    const { WIS: _omitted, ...withoutWis } = draft.abilities;
    expectSingle(
      { ...draft, abilities: withoutWis as CharacterDraft["abilities"] },
      "ABILITIES", "abilities.WIS", "Enter a score from 1 to 20.",
    );
  });

  it("reports errors in tab order", () => {
    const errors = validate(emptyDraft());
    expect(errors).toEqual([
      { tab: "GENERAL", field: "name", message: "Name is required." },
      { tab: "CLASS", field: "classes", message: "Add at least one class." },
      { tab: "SPECIES", field: "speciesId", message: "Choose a species." },
      ...(["STR", "DEX", "CON", "INT", "WIS", "CHA"] as const).map((a) => ({
        tab: "ABILITIES", field: `abilities.${a}`, message: "Enter a score from 1 to 20.",
      })),
    ]);
  });
});

describe("validateDraft with stored scores (editing an import)", () => {
  it("rejects an imported score above 20 when creating", () => {
    const draft = buildValidDraft();
    expect(validateDraft({ ...draft, abilities: { ...draft.abilities, STR: 24 } }, catalog)).toEqual([
      { tab: "ABILITIES", field: "abilities.STR", message: "Enter a score from 1 to 20." },
    ]);
  });

  it("accepts an unchanged stored score of 21-30 when editing", () => {
    const draft = buildValidDraft();
    const edited = { ...draft, abilities: { ...draft.abilities, STR: 24 } };
    expect(validateDraft(edited, catalog, { ...draft.abilities, STR: 24 })).toEqual([]);
  });

  it("rejects a changed score above 20 when editing", () => {
    const draft = buildValidDraft();
    const edited = { ...draft, abilities: { ...draft.abilities, STR: 25 } };
    expect(validateDraft(edited, catalog, { ...draft.abilities, STR: 24 })).toEqual([
      { tab: "ABILITIES", field: "abilities.STR", message: "Enter a score from 1 to 20." },
    ]);
  });

  it("rejects a stored score above 30 when editing", () => {
    const draft = buildValidDraft();
    const edited = { ...draft, abilities: { ...draft.abilities, STR: 31 } };
    expect(validateDraft(edited, catalog, { ...draft.abilities, STR: 31 })).toEqual([
      { tab: "ABILITIES", field: "abilities.STR", message: "Enter a score from 1 to 20." },
    ]);
  });

  it("a stored score only covers its own ability", () => {
    const draft = buildValidDraft();
    const edited = { ...draft, abilities: { ...draft.abilities, DEX: 24 } };
    expect(validateDraft(edited, catalog, { ...draft.abilities, STR: 24 })).toEqual([
      { tab: "ABILITIES", field: "abilities.DEX", message: "Enter a score from 1 to 20." },
    ]);
  });
});

describe("emptyDraft", () => {
  it("starts blank with no classes, species or scores", () => {
    expect(emptyDraft()).toEqual({
      name: "", age: "", faith: "", hair: "", skin: "", eyes: "", height: "", weight: "", gender: "",
      alignment: null,
      abilities: { STR: null, DEX: null, CON: null, INT: null, WIS: null, CHA: null },
      classes: [],
      speciesId: null,
      size: null,
    });
  });
});

describe("firstErrorTab / errorFor", () => {
  const errors: DraftFieldError[] = [
    { tab: "ABILITIES", field: "abilities.STR", message: "Enter a score from 1 to 20." },
    { tab: "CLASS", field: "classes", message: "Add at least one class." },
  ];

  it("follows TAB_ORDER, not the list order", () => {
    expect(TAB_ORDER).toEqual(["GENERAL", "CLASS", "SPECIES", "ABILITIES"]);
    expect(firstErrorTab(errors)).toBe("CLASS");
    expect(firstErrorTab([])).toBeNull();
  });

  it("finds a field's message", () => {
    expect(errorFor(errors, "classes")).toBe("Add at least one class.");
    expect(errorFor(errors, "name")).toBeUndefined();
  });
});
