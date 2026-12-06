import { describe, it, expect } from "vitest";
import { toEquipmentDrafts, toEquipmentRequest, validateEquipment } from "./backgroundEquipment";

describe("backgroundEquipment", () => {
  it("turns the response into drafts without any row id", () => {
    const drafts = toEquipmentDrafts([
      { id: null, quantity: 2, label: null, items: [{ id: 8, name: "Shortsword" }] },
    ]);
    expect(drafts).toEqual([
      { key: expect.any(String), quantity: 2, label: "", items: [{ id: 8, name: "Shortsword" }] },
    ]);
  });

  it("gives every draft row its own client key and never sends it", () => {
    const drafts = toEquipmentDrafts([
      { id: 1, quantity: 1, label: null, items: [{ id: 8, name: "Shortsword" }] },
      { id: 2, quantity: 1, label: null, items: [{ id: 8, name: "Shortsword" }] },
    ]);
    expect(drafts[0].key).not.toBe(drafts[1].key);
    expect(JSON.stringify(toEquipmentRequest(drafts))).not.toContain("key");
  });

  it("sends a label only for a choice and nothing but ids", () => {
    expect(
      toEquipmentRequest([
        { quantity: 1, label: " A weapon ", items: [{ id: 8, name: "Shortsword" }, { id: 9, name: "Dagger" }] },
        { quantity: 3, label: "stale", items: [{ id: 12, name: "Rope" }] },
      ]),
    ).toEqual([
      { quantity: 1, label: "A weapon", itemIds: [8, 9] },
      { quantity: 3, label: null, itemIds: [12] },
    ]);
  });

  it("refuses an empty row and a bad quantity", () => {
    expect(validateEquipment([{ quantity: 1, label: "", items: [] }])).toBe("Equipment row 1 needs at least one item.");
    expect(validateEquipment([{ quantity: 0, label: "", items: [{ id: 1 }] }])).toBe(
      "Equipment row 1 needs a quantity of at least 1.",
    );
    expect(validateEquipment([{ quantity: 1, label: "", items: [{ id: 1 }] }])).toBeNull();
  });
});
