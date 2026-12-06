import { describe, expect, it } from "vitest";
import { makeAction, makeEntry } from "@/test/itemFixtures";
import { CharacterActionDTO } from "@/types/InventoryTypes";
import { ActionDTO } from "@/types/ClassesTypes";
import { ClassDTO } from "@/types/CharacterSheetTypes";
import { featureCounterKey } from "@/hooks/useUseState";
import { modified } from "@/test/characterSheetFixtures";
import {
  abilityModifierFromCharacter,
  buildActionTree,
  buildBattleViewSegments,
  dedupeAttacksByCatalogItem,
  filterVisibleActions,
  groupActionsByType,
  groupFeatureRowsByFeatureId,
  isAttunementBlocked,
  resolveFeatureMaxUsesByKey,
  rowKey,
  routeToSubsection,
  totalCharacterLevel,
} from "./battleViewUtils";

type RowOverrides = Omit<Partial<CharacterActionDTO>, "action"> & {
  action?: Partial<ActionDTO>;
};

function itemRow(overrides: RowOverrides = {}): CharacterActionDTO {
  const { action, ...rest } = overrides;
  return {
    sourceType: "ITEM",
    inventoryEntryId: 31,
    catalogItemId: 414,
    itemName: "Ember Longsword",
    featureId: null,
    featureName: null,
    featureMaxUses: null,
    featureRegainAt: null,
    classEntryId: null,
    className: null,
    featId: null,
    characterFeatId: null,
    action: makeAction(action),
    ...rest,
  };
}

function featureRow(overrides: RowOverrides = {}): CharacterActionDTO {
  const { action, ...rest } = overrides;
  return {
    sourceType: "FEATURE",
    inventoryEntryId: null,
    catalogItemId: null,
    itemName: null,
    featureId: 5,
    featureName: "Rage",
    featureMaxUses: 2,
    featureRegainAt: "LONG_REST",
    classEntryId: 9,
    className: "Barbarian",
    featId: null,
    characterFeatId: null,
    action: makeAction(action),
    ...rest,
  };
}

describe("groupActionsByType", () => {
  it("splits a mixed list into four buckets keyed by action type", () => {
    const rows = [
      itemRow({ action: { id: 1, actionType: "ACTION" } }),
      itemRow({ action: { id: 2, actionType: "BONUS_ACTION" } }),
      featureRow({ action: { id: 3, actionType: "REACTION" } }),
      featureRow({ action: { id: 4, actionType: "FREE_ACTION" } }),
    ];

    const buckets = groupActionsByType(rows);

    expect(buckets.ACTION.map((r) => r.action.id)).toEqual([1]);
    expect(buckets.BONUS_ACTION.map((r) => r.action.id)).toEqual([2]);
    expect(buckets.REACTION.map((r) => r.action.id)).toEqual([3]);
    expect(buckets.FREE_ACTION.map((r) => r.action.id)).toEqual([4]);
  });

  it("returns an empty bucket for an action type with no rows", () => {
    const buckets = groupActionsByType([itemRow({ action: { actionType: "ACTION" } })]);
    expect(buckets.REACTION).toEqual([]);
  });
});

describe("routeToSubsection", () => {
  it("routes a weapon attack item row to ATTACKS", () => {
    const row = itemRow({ action: { weaponAttack: true } });
    expect(routeToSubsection(row)).toBe("ATTACKS");
  });

  it("routes a non-attack item row to ITEMS", () => {
    const row = itemRow({ action: { weaponAttack: false } });
    expect(routeToSubsection(row)).toBe("ITEMS");
  });

  it("routes a FEATURE row to ABILITIES regardless of weaponAttack", () => {
    const row = featureRow({ action: { weaponAttack: false } });
    expect(routeToSubsection(row)).toBe("ABILITIES");
  });
});

describe("dedupeAttacksByCatalogItem", () => {
  it("collapses two inventory entries of the same weapon into one attack row", () => {
    const rows = [
      itemRow({ inventoryEntryId: 31, catalogItemId: 414, action: { id: 900, weaponAttack: true } }),
      itemRow({ inventoryEntryId: 32, catalogItemId: 414, action: { id: 900, weaponAttack: true } }),
    ];

    const result = dedupeAttacksByCatalogItem(rows);

    expect(result).toHaveLength(1);
    expect(result[0].inventoryEntryId).toBe(31);
  });

  it("keeps attacks from different catalog items distinct", () => {
    const rows = [
      itemRow({ inventoryEntryId: 31, catalogItemId: 414, action: { id: 900, weaponAttack: true } }),
      itemRow({ inventoryEntryId: 32, catalogItemId: 415, action: { id: 950, weaponAttack: true } }),
    ];

    expect(dedupeAttacksByCatalogItem(rows)).toHaveLength(2);
  });

  it("dedupes three copies down to one", () => {
    const rows = [31, 32, 33].map((entryId) =>
      itemRow({ inventoryEntryId: entryId, catalogItemId: 414, action: { id: 900, weaponAttack: true } }),
    );
    expect(dedupeAttacksByCatalogItem(rows)).toHaveLength(1);
  });
});

describe("isAttunementBlocked / filterVisibleActions", () => {
  it("hides an item action that requires attunement on an unattuned entry", () => {
    const entriesById = new Map([[31, makeEntry({ id: 31, attuned: false })]]);
    const row = itemRow({ inventoryEntryId: 31, action: { requiresAttunement: true } });

    expect(isAttunementBlocked(row, entriesById)).toBe(true);
    expect(filterVisibleActions([row], entriesById)).toEqual([]);
  });

  it("shows an item action that requires attunement on an attuned entry", () => {
    const entriesById = new Map([[31, makeEntry({ id: 31, attuned: true })]]);
    const row = itemRow({ inventoryEntryId: 31, action: { requiresAttunement: true } });

    expect(isAttunementBlocked(row, entriesById)).toBe(false);
    expect(filterVisibleActions([row], entriesById)).toEqual([row]);
  });

  it("never blocks a row that does not require attunement", () => {
    const entriesById = new Map([[31, makeEntry({ id: 31, attuned: false })]]);
    const row = itemRow({ inventoryEntryId: 31, action: { requiresAttunement: false } });

    expect(isAttunementBlocked(row, entriesById)).toBe(false);
  });

  it("never blocks a FEATURE row, since requiresAttunement is always false there", () => {
    const row = featureRow({ action: { requiresAttunement: false } });
    expect(isAttunementBlocked(row, new Map())).toBe(false);
  });
});

describe("buildActionTree", () => {
  it("nests a sub-entry under its parent from the same list", () => {
    const parent = itemRow({ inventoryEntryId: 31, action: { id: 901, parentActionId: null } });
    const child = itemRow({ inventoryEntryId: 31, action: { id: 902, parentActionId: 901 } });

    const tree = buildActionTree([parent, child]);

    expect(tree).toHaveLength(1);
    expect(tree[0].row).toBe(parent);
    expect(tree[0].children).toEqual([child]);
  });

  it("treats a row whose parentActionId points outside the list as top-level", () => {
    const row = itemRow({ inventoryEntryId: 31, action: { id: 902, parentActionId: 999 } });

    const tree = buildActionTree([row]);

    expect(tree).toHaveLength(1);
    expect(tree[0].row).toBe(row);
    expect(tree[0].children).toEqual([]);
  });

  it("treats a null parentActionId as top-level", () => {
    const row = itemRow({ action: { id: 1, parentActionId: null } });
    const tree = buildActionTree([row]);
    expect(tree).toHaveLength(1);
    expect(tree[0].children).toEqual([]);
  });

  it("does not nest across two different inventory entries even with matching action ids", () => {
    // Two copies of the same item can carry the same catalog action ids --
    // nesting must stay scoped to one entry.
    const parentA = itemRow({ inventoryEntryId: 31, action: { id: 901, parentActionId: null } });
    const childA = itemRow({ inventoryEntryId: 31, action: { id: 902, parentActionId: 901 } });
    const parentB = itemRow({ inventoryEntryId: 32, action: { id: 901, parentActionId: null } });

    const tree = buildActionTree([parentA, childA, parentB]);

    expect(tree).toHaveLength(2);
    const nodeA = tree.find((n) => n.row.inventoryEntryId === 31);
    const nodeB = tree.find((n) => n.row.inventoryEntryId === 32);
    expect(nodeA?.children).toEqual([childA]);
    expect(nodeB?.children).toEqual([]);
  });

  it("scopes FEATURE nesting to the same feature and class entry occurrence", () => {
    const parent = featureRow({ classEntryId: 9, action: { id: 10, parentActionId: null } });
    const child = featureRow({ classEntryId: 9, action: { id: 11, parentActionId: 10 } });
    const otherOccurrence = featureRow({ classEntryId: 12, action: { id: 10, parentActionId: null } });

    const tree = buildActionTree([parent, child, otherOccurrence]);

    expect(tree).toHaveLength(2);
    const nodeParent = tree.find((n) => n.row.classEntryId === 9);
    const nodeOther = tree.find((n) => n.row.classEntryId === 12);
    expect(nodeParent?.children).toEqual([child]);
    expect(nodeOther?.children).toEqual([]);
  });

  it("keeps two copies of a repeatable feat apart (feats F1)", () => {
    const rows = [1, 2].flatMap((characterFeatId) => [
      featureRow({ classEntryId: null, className: "Tough", featId: 10, characterFeatId, action: { id: 700, parentActionId: null } }),
      featureRow({ classEntryId: null, className: "Tough", featId: 10, characterFeatId, action: { id: 701, parentActionId: 700 } }),
    ]);

    const tree = buildActionTree(rows);

    expect(tree).toHaveLength(2);
    expect(tree.map((node) => node.children.length)).toEqual([1, 1]);
    expect(rowKey(tree[0].row)).not.toBe(rowKey(tree[1].row));
  });
});

describe("groupFeatureRowsByFeatureId", () => {
  it("groups a Feature with three actions into three rows but one counter group", () => {
    const rows = [
      featureRow({ featureId: 5, action: { id: 10, actionType: "ACTION" } }),
      featureRow({ featureId: 5, action: { id: 11, actionType: "BONUS_ACTION" } }),
      featureRow({ featureId: 5, action: { id: 12, actionType: "REACTION" } }),
    ];

    const groups = groupFeatureRowsByFeatureId(rows);

    expect(groups.size).toBe(1);
    const group = groups.get(featureCounterKey(5, null));
    expect(group?.rows).toHaveLength(3);
    expect(group?.featureMaxUses).toBe(2);
  });

  it("keeps two different Features in two separate groups", () => {
    const rows = [
      featureRow({ featureId: 5, featureName: "Rage", action: { id: 10 } }),
      featureRow({ featureId: 6, featureName: "Second Wind", action: { id: 20 } }),
    ];

    const groups = groupFeatureRowsByFeatureId(rows);

    expect(groups.size).toBe(2);
    expect(groups.get(featureCounterKey(5, null))?.featureName).toBe("Rage");
    expect(groups.get(featureCounterKey(6, null))?.featureName).toBe("Second Wind");
  });

  it("ignores ITEM rows", () => {
    const groups = groupFeatureRowsByFeatureId([itemRow()]);
    expect(groups.size).toBe(0);
  });

  // feats F1: two copies of the same repeatable feat's Feature share a
  // featureId but must never share a use-counter pool.
  it("keeps two copies of a repeatable feat's Feature in separate groups, keyed by characterFeatId", () => {
    const rows = [
      featureRow({ featureId: 20, characterFeatId: 1, featureName: "Tough", featureUsed: 0 }),
      featureRow({ featureId: 20, characterFeatId: 2, featureName: "Tough", featureUsed: 1 }),
    ];

    const groups = groupFeatureRowsByFeatureId(rows);

    expect(groups.size).toBe(2);
    expect(groups.get(featureCounterKey(20, 1))?.featureUsed).toBe(0);
    expect(groups.get(featureCounterKey(20, 2))?.featureUsed).toBe(1);
  });

  it("carries the uses-formula fields and featureUsed through to the group", () => {
    const rows = [
      featureRow({
        featureId: 5,
        usesSource: "PER_LEVEL",
        usesPerLevelMultiplier: 1,
        featureUsed: 3,
      }),
    ];

    const group = groupFeatureRowsByFeatureId(rows).get(featureCounterKey(5, null));

    expect(group?.usesSource).toBe("PER_LEVEL");
    expect(group?.usesPerLevelMultiplier).toBe(1);
    expect(group?.featureUsed).toBe(3);
  });
});

describe("totalCharacterLevel", () => {
  it("sums every class entry's level", () => {
    const classes: ClassDTO[] = [
      { id: 1, classId: 1, className: "Barbarian", hitDie: "D12", level: 6, firstClass: false, spellcasting: [] },
      { id: 2, classId: 2, className: "Rogue", hitDie: "D8", level: 3, firstClass: false, spellcasting: [] },
    ];
    expect(totalCharacterLevel(classes)).toBe(9);
  });

  it("returns 0 for no classes", () => {
    expect(totalCharacterLevel([])).toBe(0);
  });
});

describe("abilityModifierFromCharacter", () => {
  it("computes the standard D&D modifier off the character's final (modified) score", () => {
    const character = { charisma: modified(8) } as Parameters<typeof abilityModifierFromCharacter>[0];
    const mod = abilityModifierFromCharacter(character);
    expect(mod("CHA")).toBe(-1); // floor(8/2) - 5
  });

  it("returns 0 for an ability score never imported (null)", () => {
    const character = { strength: null } as Parameters<typeof abilityModifierFromCharacter>[0];
    const mod = abilityModifierFromCharacter(character);
    expect(mod("STR")).toBe(0);
  });
});

describe("resolveFeatureMaxUsesByKey", () => {
  const flatMod = () => 0;

  it("resolves a PER_LEVEL Feature off the character's total level", () => {
    const rows = [
      featureRow({
        featureId: 5,
        classEntryId: null,
        usesSource: "PER_LEVEL",
        usesPerLevelMultiplier: 1,
      }),
    ];
    const result = resolveFeatureMaxUsesByKey(rows, [], 7, flatMod);
    expect(result.get(featureCounterKey(5, null))).toBe(7);
  });

  // The task brief's acceptance case: Rage's useRows carry-forward, entered
  // through a class entry at level 6 -> 4 max uses (not the character's
  // total level, and not the raw legacy featureMaxUses field).
  it("resolves Rage's useRows through levelBasisFor at class entry level 6 to 4", () => {
    const classes: ClassDTO[] = [
      { id: 9, classId: 9, className: "Barbarian", hitDie: "D12", level: 6, firstClass: false, spellcasting: [] },
    ];
    const rows = [
      featureRow({
        featureId: 5,
        classEntryId: 9,
        featureMaxUses: null,
        useRows: [
          { level: 1, maxUses: 2 },
          { level: 3, maxUses: 3 },
          { level: 6, maxUses: 4 },
          { level: 17, maxUses: 6 },
          { level: 20, maxUses: null },
        ],
      }),
    ];
    const result = resolveFeatureMaxUsesByKey(rows, classes, 6, flatMod);
    expect(result.get(featureCounterKey(5, null))).toBe(4);
  });

  it("resolves to undefined when the Feature has no uses formula at all", () => {
    const rows = [featureRow({ featureId: 5, featureMaxUses: null })];
    const result = resolveFeatureMaxUsesByKey(rows, [], 1, flatMod);
    expect(result.get(featureCounterKey(5, null))).toBeUndefined();
  });

  // C1 CONTRACT TEST: a verbatim backend-shaped JSON row, spelled with
  // CharacterActionDTO.java's ACTUAL field names -- usesSource/usesFlat/
  // usesAbility/usesPerLevelMultiplier/useRows, unprefixed (only
  // featureMaxUses/featureRegainAt/featureUsed carry the "feature" prefix on
  // the wire). This is a regression guard against the FE inventing a
  // "featureUses*"/"featureUseRows" prefix that doesn't exist on the
  // backend -- that mismatch would silently blank every feature counter
  // against real data (grouping would carry through `undefined` for every
  // uses-formula field, and resolveMaxUses would resolve every Feature to
  // "no uses" no matter what the server actually sent). Deliberately NOT
  // built through the featureRow() fixture above -- a fixture helper that
  // itself used the wrong names would hide exactly this bug.
  it("CONTRACT: resolves a verbatim backend-shaped row (unprefixed usesSource/usesFlat/useRows) to its real max", () => {
    const backendRow = JSON.parse(`{
      "sourceType": "FEATURE",
      "inventoryEntryId": null,
      "catalogItemId": null,
      "itemName": null,
      "featureId": 5,
      "featureName": "Rage",
      "featureMaxUses": null,
      "featureRegainAt": "LONG_REST",
      "usesSource": "FLAT",
      "usesFlat": 2,
      "usesAbility": null,
      "usesPerLevelMultiplier": null,
      "useRows": [],
      "classEntryId": null,
      "className": "Barbarian",
      "featId": null,
      "characterFeatId": null,
      "featureUsed": 0,
      "action": { "id": 10, "actionType": "ACTION" }
    }`) as CharacterActionDTO;

    const groups = groupFeatureRowsByFeatureId([backendRow]);
    const group = groups.get(featureCounterKey(5, null));
    expect(group?.usesSource).toBe("FLAT");
    expect(group?.usesFlat).toBe(2);

    const result = resolveFeatureMaxUsesByKey([backendRow], [], 1, flatMod);
    expect(result.get(featureCounterKey(5, null))).toBe(2);
  });
});

describe("buildBattleViewSegments", () => {
  it("always returns all four segments in order, even when empty", () => {
    const segments = buildBattleViewSegments([], new Map());
    expect(segments.map((s) => s.actionType)).toEqual([
      "ACTION",
      "BONUS_ACTION",
      "REACTION",
      "FREE_ACTION",
    ]);
    for (const segment of segments) {
      expect(segment.attacks).toEqual([]);
      expect(segment.abilities).toEqual([]);
      expect(segment.items).toEqual([]);
    }
  });

  it("routes a weapon attack, an item ability and a feature ability into their subsections", () => {
    const attack = itemRow({
      inventoryEntryId: 31,
      catalogItemId: 414,
      action: { id: 900, actionType: "ACTION", weaponAttack: true },
    });
    const itemAbility = itemRow({
      inventoryEntryId: 40,
      catalogItemId: 500,
      action: { id: 950, actionType: "ACTION", weaponAttack: false },
    });
    const featureAbility = featureRow({
      action: { id: 10, actionType: "ACTION" },
    });

    const segments = buildBattleViewSegments(
      [attack, itemAbility, featureAbility],
      new Map(),
    );
    const actionSegment = segments.find((s) => s.actionType === "ACTION")!;

    expect(actionSegment.attacks).toEqual([attack]);
    expect(actionSegment.items.map((n) => n.row)).toEqual([itemAbility]);
    expect(actionSegment.abilities.map((n) => n.row)).toEqual([featureAbility]);
  });

  it("dedupes attacks and hides attunement-blocked items end to end", () => {
    const entriesById = new Map([
      [31, makeEntry({ id: 31, attuned: false })],
      [32, makeEntry({ id: 32, attuned: false })],
    ]);
    const attackCopyOne = itemRow({
      inventoryEntryId: 31,
      catalogItemId: 414,
      action: { id: 900, actionType: "ACTION", weaponAttack: true },
    });
    const attackCopyTwo = itemRow({
      inventoryEntryId: 32,
      catalogItemId: 414,
      action: { id: 900, actionType: "ACTION", weaponAttack: true },
    });
    const blockedItem = itemRow({
      inventoryEntryId: 31,
      catalogItemId: 700,
      action: { id: 800, actionType: "ACTION", weaponAttack: false, requiresAttunement: true },
    });

    const segments = buildBattleViewSegments(
      [attackCopyOne, attackCopyTwo, blockedItem],
      entriesById,
    );
    const actionSegment = segments.find((s) => s.actionType === "ACTION")!;

    expect(actionSegment.attacks).toHaveLength(1);
    expect(actionSegment.items).toEqual([]);
  });
});
