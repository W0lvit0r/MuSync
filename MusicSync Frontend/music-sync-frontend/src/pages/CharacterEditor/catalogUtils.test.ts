import { describe, it, expect } from "vitest";
import { selectableClasses } from "./catalogUtils";
import { buildCatalog, buildCatalogClass } from "@/test/characterEditorFixtures";

describe("selectableClasses", () => {
  it("leaves out globals that a homebrew class replaces", () => {
    const catalog = buildCatalog();
    catalog.classes[0] = { ...catalog.classes[0], replacedById: 4 };
    catalog.classes.push(buildCatalogClass({ id: 4, name: "Fighter (Homebrew)", homebrew: true }));

    expect(selectableClasses(catalog).map((c) => c.name)).toEqual(["Wizard", "Commoner", "Fighter (Homebrew)"]);
  });

  it("treats a missing replacedById as not replaced", () => {
    const catalog = buildCatalog();
    delete (catalog.classes[0] as { replacedById?: number | null }).replacedById;

    expect(selectableClasses(catalog).map((c) => c.id)).toEqual([1, 2, 3]);
  });

  it("keeps every class when nothing is replaced", () => {
    expect(selectableClasses(buildCatalog()).map((c) => c.id)).toEqual([1, 2, 3]);
  });
});
