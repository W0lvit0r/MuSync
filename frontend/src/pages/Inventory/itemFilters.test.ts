import { describe, it, expect } from "vitest";
import { EMPTY_ITEM_FILTERS, filterCatalog, filterEntries } from "./itemFilters";
import { makeArmorItem, makeEntry, makeItem, makeWeaponItem } from "@/test/itemFixtures";

const torch = makeItem({ id: 1, name: "Torch" });
const potion = makeItem({ id: 2, name: "potion of Healing", itemType: "MAGIC_ITEMS", rarity: "UNCOMMON" });
const armor = makeArmorItem({ id: 3 });
const sword = makeWeaponItem({ id: 4 });
const all = [torch, sword, potion, armor];

describe("itemFilters", () => {
  it("sorts by name case-insensitively with no filters", () => {
    expect(filterCatalog(all, EMPTY_ITEM_FILTERS).map((i) => i.id)).toEqual([4, 2, 3, 1]);
  });

  it("filters by category", () => {
    expect(filterCatalog(all, { ...EMPTY_ITEM_FILTERS, category: "WEAPON" })).toEqual([sword]);
  });

  it("applies itemType only for general items", () => {
    expect(
      filterCatalog(all, { ...EMPTY_ITEM_FILTERS, category: "GENERAL_ITEM", itemType: "MAGIC_ITEMS" }),
    ).toEqual([potion]);
    expect(
      filterCatalog(all, { ...EMPTY_ITEM_FILTERS, category: "ALL", itemType: "MAGIC_ITEMS" }),
    ).toHaveLength(4);
  });

  it("filters by rarity and name search", () => {
    expect(filterCatalog(all, { ...EMPTY_ITEM_FILTERS, rarity: "UNCOMMON" })).toEqual([potion]);
    expect(filterCatalog(all, { ...EMPTY_ITEM_FILTERS, search: " TOR " })).toEqual([torch]);
  });

  it("filters entries by their item and keeps copies ordered by entry id", () => {
    const entries = [
      makeEntry({ id: 12, catalogItem: sword }),
      makeEntry({ id: 10, catalogItem: torch }),
      makeEntry({ id: 11, catalogItem: sword }),
    ];
    expect(filterEntries(entries, EMPTY_ITEM_FILTERS).map((e) => e.id)).toEqual([11, 12, 10]);
    expect(
      filterEntries(entries, { ...EMPTY_ITEM_FILTERS, category: "GENERAL_ITEM" }).map((e) => e.id),
    ).toEqual([10]);
  });
});
