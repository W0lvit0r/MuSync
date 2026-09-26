import { describe, it, expect } from "vitest";
import {
  characterLabel,
  countAttuned,
  hasAttunementOnlyAbilities,
  isGlobalItem,
  selectionKey,
  sortItemActions,
  splitByAttunement,
} from "./InventoryTypes";
import { makeAction, makeEntry, makeItem, makePassive } from "@/test/itemFixtures";

describe("InventoryTypes helpers", () => {
  it("isGlobalItem is true only for campaignId null", () => {
    expect(isGlobalItem({ campaignId: null })).toBe(true);
    expect(isGlobalItem({ campaignId: 1 })).toBe(false);
  });

  it("countAttuned counts attuned entries", () => {
    expect(
      countAttuned([
        makeEntry({ id: 1, attuned: true }),
        makeEntry({ id: 2, attuned: false }),
        makeEntry({ id: 3, attuned: true }),
      ]),
    ).toBe(2);
  });

  it("sortItemActions puts the weapon attack first, then sorts by id", () => {
    const sorted = sortItemActions([
      makeAction({ id: 5 }),
      makeAction({ id: 9, weaponAttack: true, isAttack: true }),
      makeAction({ id: 2 }),
    ]);
    expect(sorted.map((a) => a.id)).toEqual([9, 2, 5]);
  });

  it("splitByAttunement groups actions and passives by requiresAttunement", () => {
    const item = makeItem({
      actions: [
        makeAction({ id: 3, requiresAttunement: true }),
        makeAction({ id: 1 }),
      ],
      passives: [
        makePassive({ id: 8 }),
        makePassive({ id: 4, requiresAttunement: true }),
      ],
    });
    const groups = splitByAttunement(item);
    expect(groups.always.actions.map((a) => a.id)).toEqual([1]);
    expect(groups.always.passives.map((p) => p.id)).toEqual([8]);
    expect(groups.attuned.actions.map((a) => a.id)).toEqual([3]);
    expect(groups.attuned.passives.map((p) => p.id)).toEqual([4]);
  });

  it("hasAttunementOnlyAbilities detects attunement-only actions or passives", () => {
    expect(hasAttunementOnlyAbilities(makeItem({}))).toBe(false);
    expect(
      hasAttunementOnlyAbilities(
        makeItem({ passives: [makePassive({ requiresAttunement: true })] }),
      ),
    ).toBe(true);
  });

  it("characterLabel falls back for missing names", () => {
    expect(
      characterLabel({ characterId: 7, name: "Ivy", ownerId: 5, ownerName: "Anna" }),
    ).toBe("Ivy · Anna");
    expect(
      characterLabel({ characterId: 9, name: null, ownerId: 6, ownerName: null }),
    ).toBe("Unnamed character");
  });

  it("selectionKey is stable per selection", () => {
    expect(selectionKey({ kind: "character", characterId: 7 })).toBe("character-7");
    expect(selectionKey({ kind: "party" })).toBe("party");
    expect(selectionKey(null)).toBe("none");
  });
});
