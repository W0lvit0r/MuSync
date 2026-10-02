import { describe, it, expect } from "vitest";
import { availableClasses, featuresUpTo, levelOptions } from "./classTabUtils";
import { buildCatalog, buildCatalogClass, buildValidDraft } from "@/test/characterEditorFixtures";
import type { FeatureDTO } from "@/types/ClassesTypes";

function feature(name: string, level: number): FeatureDTO {
  return {
    id: level * 100 + name.length, kind: "GRANTED", name, level, description: "",
    maxUses: null, regainAt: null, actions: [], passives: [], options: [], pickCounts: [],
  };
}

describe("levelOptions", () => {
  const draft = buildValidDraft({
    classes: [{ classId: 1, level: 15, subclassId: null }, { classId: 2, level: 2, subclassId: null }],
  });
  it("caps a new entry by the total of all entries", () => {
    expect(levelOptions(draft, null)).toEqual([1, 2, 3]);
  });
  it("caps an existing entry by the other entries only", () => {
    expect(levelOptions(draft, 1)).toEqual([1, 2, 3, 4, 5]);
    expect(levelOptions(draft, 0)).toHaveLength(18);
  });
  it("is empty when nothing is left", () => {
    const full = buildValidDraft({ classes: [{ classId: 1, level: 20, subclassId: null }] });
    expect(levelOptions(full, null)).toEqual([]);
  });
});

describe("availableClasses", () => {
  it("excludes chosen and replaced classes", () => {
    const catalog = buildCatalog();
    catalog.classes.push(buildCatalogClass({ id: 4, name: "Old", replacedById: 5 }));
    const draft = buildValidDraft({ classes: [{ classId: 1, level: 3, subclassId: null }] });
    expect(availableClasses(draft, catalog).map((c) => c.id)).toEqual([2, 3]);
  });
});

describe("featuresUpTo", () => {
  it("keeps level <= n sorted by level then name", () => {
    const list = [feature("B", 3), feature("Z", 1), feature("A", 3), feature("C", 5)];
    expect(featuresUpTo(list, 3).map((f) => f.name)).toEqual(["Z", "A", "B"]);
  });
});
