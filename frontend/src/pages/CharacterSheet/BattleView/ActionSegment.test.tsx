import { describe, expect, it, vi } from "vitest";
import { fireEvent, render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { makeAction, makeEntry, makeWeaponItem } from "@/test/itemFixtures";
import { ActionDTO, ActionType } from "@/types/ClassesTypes";
import { CastingTime } from "@/types/SpellsTypes";
import { CharacterActionDTO, InventoryItemDTO } from "@/types/InventoryTypes";
import { featureCounterKey } from "@/hooks/useUseState";
import { UseCounterContext } from "./AbilityRow";
import ActionSegment from "./ActionSegment";
import { buildActionTree, BattleViewSegment } from "./battleViewUtils";

function itemRow(overrides: Partial<ActionDTO> = {}, rowOverrides: Partial<CharacterActionDTO> = {}): CharacterActionDTO {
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
    action: makeAction({ actionType: "ACTION", ...overrides }),
    ...rowOverrides,
  };
}

function featureRow(overrides: Partial<ActionDTO> = {}, rowOverrides: Partial<CharacterActionDTO> = {}): CharacterActionDTO {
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
    action: makeAction({ actionType: "ACTION", ...overrides }),
    ...rowOverrides,
  };
}

function emptySegment(overrides: Partial<BattleViewSegment> = {}): BattleViewSegment {
  return {
    actionType: "ACTION",
    attacks: [],
    abilities: [],
    items: [],
    ...overrides,
  };
}

const entriesById = new Map<number, InventoryItemDTO>([
  [31, makeEntry({ id: 31, catalogItem: makeWeaponItem() })],
]);

describe("ActionSegment", () => {
  it("renders its header and Spells button even when entirely empty", () => {
    render(
      <ActionSegment
        segment={emptySegment()}
        defaultExpanded={false}
        entriesById={entriesById}
        showAbilitiesHint={false}
        showSpells
      />,
    );
    expect(screen.getByText("Action")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Spells" })).toBeInTheDocument();
  });

  it("starts expanded when defaultExpanded is true", () => {
    render(
      <ActionSegment
        segment={emptySegment()}
        defaultExpanded={true}
        entriesById={entriesById}
        showAbilitiesHint={false}
        showSpells
      />,
    );
    expect(screen.getByText("Abilities")).toBeInTheDocument();
  });

  it("starts collapsed when defaultExpanded is false", () => {
    render(
      <ActionSegment
        segment={emptySegment({ actionType: "BONUS_ACTION" })}
        defaultExpanded={false}
        entriesById={entriesById}
        showAbilitiesHint={false}
        showSpells
      />,
    );
    expect(screen.queryByText("Items")).not.toBeInTheDocument();
  });

  it("toggles expansion when the header is clicked, and stays clickable only there", () => {
    render(
      <ActionSegment
        segment={emptySegment()}
        defaultExpanded={false}
        entriesById={entriesById}
        showAbilitiesHint={false}
        showSpells
      />,
    );
    expect(screen.queryByText("Abilities")).not.toBeInTheDocument();

    fireEvent.click(screen.getByText("Action"));
    expect(screen.getByText("Abilities")).toBeInTheDocument();

    fireEvent.click(screen.getByText("Action"));
    expect(screen.queryByText("Abilities")).not.toBeInTheDocument();
  });

  // R4: onOpenSpells is optional -- without it the button renders and does
  // nothing, so call sites that don't pass it keep compiling.
  it("without onOpenSpells the Spells button does nothing -- clicking it does not toggle the segment", () => {
    render(
      <ActionSegment
        segment={emptySegment()}
        defaultExpanded={false}
        entriesById={entriesById}
        showAbilitiesHint={false}
        showSpells
      />,
    );
    fireEvent.click(screen.getByRole("button", { name: "Spells" }));
    expect(screen.queryByText("Abilities")).not.toBeInTheDocument();
  });

  it("renders an Attacks subsection for the Action segment", () => {
    const attack = itemRow({ id: 900, weaponAttack: true });
    render(
      <ActionSegment
        segment={emptySegment({ attacks: [attack] })}
        defaultExpanded={true}
        entriesById={entriesById}
        showAbilitiesHint={false}
        showSpells
      />,
    );
    expect(screen.getByText("Attacks")).toBeInTheDocument();
    expect(screen.getByTestId("attack-row")).toBeInTheDocument();
  });

  // E2 sheet-parity Task 9: an attack row's scaling/LEVEL damage resolves
  // against levelBasisFor(row, classes, totalLevel) -- ActionSegment computes
  // it and hands it to AttackRow, since AttackRow itself owns neither
  // classes nor totalLevel.
  describe("attack damage scaling (Task 9)", () => {
    it("resolves a class-linked attack's scaling row off that class entry's level", () => {
      const attack = itemRow(
        {
          id: 900,
          weaponAttack: true,
          damages: [
            {
              id: 1,
              die: "D6",
              amount: 1,
              baseDamage: null,
              damageType: "FIRE",
              scalingRows: [
                { classLevel: 1, amount: 1, die: null, flatDamage: null },
                { classLevel: 5, amount: 3, die: null, flatDamage: null },
              ],
            },
          ],
        },
        { classEntryId: 9 },
      );
      render(
        <ActionSegment
          segment={emptySegment({ attacks: [attack] })}
          defaultExpanded={true}
          entriesById={entriesById}
          showAbilitiesHint={false}
          showSpells
          classes={[{ id: 9, classId: null, className: "Rogue", hitDie: "D8", level: 5, firstClass: false, spellcasting: [] }]}
          totalLevel={5}
        />,
      );
      expect(screen.getByTestId("attack-damages")).toHaveTextContent("3d6 fire");
    });

    it("falls back to the unscaled base when classes/totalLevel are omitted", () => {
      const attack = itemRow({
        id: 900,
        weaponAttack: true,
        damages: [
          {
            id: 1,
            die: "D6",
            amount: 1,
            baseDamage: null,
            damageType: "FIRE",
            scalingRows: [{ classLevel: 5, amount: 3, die: null, flatDamage: null }],
          },
        ],
      });
      render(
        <ActionSegment
          segment={emptySegment({ attacks: [attack] })}
          defaultExpanded={true}
          entriesById={entriesById}
          showAbilitiesHint={false}
          showSpells
        />,
      );
      expect(screen.getByTestId("attack-damages")).toHaveTextContent("1d6 fire");
    });
  });

  // Fix round 1: the design spec calls for the Attacks heading to carry a
  // count of attacks remaining this turn. No turn state or attacks-per-turn
  // value exists anywhere in this epic, so it's a static placeholder next
  // to the heading -- present only where Attacks itself renders. Fix round
  // 2 (requester's call) put a word on it -- "1 / 1 left" -- so a bare
  // fraction doesn't read as unfinished.
  it("shows a labeled attacks-remaining placeholder beside the Attacks heading when there are attacks", () => {
    const attack = itemRow({ id: 900, weaponAttack: true });
    render(
      <ActionSegment
        segment={emptySegment({ attacks: [attack] })}
        defaultExpanded={true}
        entriesById={entriesById}
        showAbilitiesHint={false}
        showSpells
      />,
    );
    expect(screen.getByText("Attacks")).toBeInTheDocument();
    expect(screen.getByText("1 / 1 left")).toBeInTheDocument();
  });

  // Fix round 2 (requester's call): a bare "ATTACKS 1 / 1" heading floating
  // over empty space was the most unfinished-looking thing in the view.
  // Hide the whole Attacks subsection -- heading and count both -- when
  // there are no weapon attacks, rather than just the row list.
  it("hides the Attacks heading and count entirely when the Action segment has no attacks", () => {
    render(
      <ActionSegment
        segment={emptySegment()}
        defaultExpanded={true}
        entriesById={entriesById}
        showAbilitiesHint={false}
        showSpells
      />,
    );
    expect(screen.queryByText("Attacks")).not.toBeInTheDocument();
    expect(screen.queryByText("1 / 1 left")).not.toBeInTheDocument();
  });

  // Deliberate asymmetry with the fix above: Abilities and Items keep
  // their headings when empty (the requester's decision) -- only Attacks'
  // dangling count made hiding worth it there.
  it("keeps the Abilities and Items headings even when both subsections are empty", () => {
    render(
      <ActionSegment
        segment={emptySegment()}
        defaultExpanded={true}
        entriesById={entriesById}
        showAbilitiesHint={false}
        showSpells
      />,
    );
    expect(screen.getByText("Abilities")).toBeInTheDocument();
    expect(screen.getByText("Items")).toBeInTheDocument();
  });

  it("does not show the attacks-remaining placeholder in a segment with no Attacks subsection", () => {
    render(
      <ActionSegment
        segment={emptySegment({ actionType: "BONUS_ACTION" })}
        defaultExpanded={true}
        entriesById={entriesById}
        showAbilitiesHint={false}
        showSpells
      />,
    );
    expect(screen.queryByText("Attacks")).not.toBeInTheDocument();
    expect(screen.queryByText("1 / 1 left")).not.toBeInTheDocument();
  });

  it("Free Action has Abilities and Items but no Attacks, even if a row were somehow present", () => {
    const attack = itemRow({ id: 900, weaponAttack: true });
    render(
      <ActionSegment
        segment={emptySegment({ actionType: "FREE_ACTION", attacks: [attack] })}
        defaultExpanded={true}
        entriesById={entriesById}
        showAbilitiesHint={false}
        showSpells
      />,
    );
    expect(screen.queryByText("Attacks")).not.toBeInTheDocument();
    expect(screen.queryByTestId("attack-row")).not.toBeInTheDocument();
    expect(screen.getByText("Abilities")).toBeInTheDocument();
    expect(screen.getByText("Items")).toBeInTheDocument();
  });

  it("shows the no-class-abilities hint when Abilities is empty and showAbilitiesHint is true", () => {
    render(
      <ActionSegment
        segment={emptySegment()}
        defaultExpanded={true}
        entriesById={entriesById}
        showAbilitiesHint={true}
        showSpells
      />,
    );
    expect(screen.getByTestId("abilities-hint")).toBeInTheDocument();
  });

  it("does not show the hint when Abilities actually has rows", () => {
    const ability = featureRow({ id: 10 });
    render(
      <ActionSegment
        segment={emptySegment({ abilities: buildActionTree([ability]) })}
        defaultExpanded={true}
        entriesById={entriesById}
        showAbilitiesHint={true}
        showSpells
      />,
    );
    expect(screen.queryByTestId("abilities-hint")).not.toBeInTheDocument();
  });

  it("does not show the hint when showAbilitiesHint is false, even with no abilities", () => {
    render(
      <ActionSegment
        segment={emptySegment()}
        defaultExpanded={true}
        entriesById={entriesById}
        showAbilitiesHint={false}
        showSpells
      />,
    );
    expect(screen.queryByTestId("abilities-hint")).not.toBeInTheDocument();
  });

  // The bug this task closes: a Feature yields one row per action it
  // grants, and featureMaxUses repeats identically on every one of them.
  // Rage here has two uses but grants three actions (three separate
  // top-level rows, none nested under another -- exactly the shape that
  // tripled the counter before this fix). It must still draw as one
  // two-hexagon counter, not three.
  it("draws a Feature's use-counter once per Feature, not once per action it grants", () => {
    const rageActions = [
      featureRow({ id: 10, actionType: "ACTION" }),
      featureRow({ id: 11, actionType: "ACTION" }),
      featureRow({ id: 12, actionType: "ACTION" }),
    ];
    render(
      <ActionSegment
        segment={emptySegment({ abilities: buildActionTree(rageActions) })}
        defaultExpanded={true}
        entriesById={entriesById}
        showAbilitiesHint={false}
        showSpells
        maxUsesByKey={new Map([[featureCounterKey(5, null), 2]])}
      />,
    );

    // Three ability rows for the three actions Rage grants...
    expect(screen.getAllByTestId("ability-row")).toHaveLength(3);
    // ...but the two-use pool is drawn once, as two hexagons, not six.
    expect(screen.getAllByTestId("use-hexagon")).toHaveLength(2);
  });

  it("keeps two different Features' counters separate", () => {
    const rows = [
      featureRow({ id: 10 }, { featureId: 5, featureName: "Rage" }),
      featureRow({ id: 11 }, { featureId: 5, featureName: "Rage" }),
      featureRow({ id: 20 }, { featureId: 6, featureName: "Second Wind" }),
    ];
    render(
      <ActionSegment
        segment={emptySegment({ abilities: buildActionTree(rows) })}
        defaultExpanded={true}
        entriesById={entriesById}
        showAbilitiesHint={false}
        showSpells
        maxUsesByKey={
          new Map([
            [featureCounterKey(5, null), 2],
            [featureCounterKey(6, null), 1],
          ])
        }
      />,
    );
    // Rage's 2 + Second Wind's 1 = 3 hexagons total, across two counters.
    expect(screen.getAllByTestId("use-hexagon")).toHaveLength(3);
  });

  it("renders Items rows independently of the Abilities counter logic", () => {
    const item = itemRow({ id: 950, weaponAttack: false }, { inventoryEntryId: 40 });
    render(
      <ActionSegment
        segment={emptySegment({ items: buildActionTree([item]) })}
        defaultExpanded={true}
        entriesById={entriesById}
        showAbilitiesHint={false}
        showSpells
      />,
    );
    // Abilities is empty (and the hint is off), so the only row in the tree
    // belongs to Items.
    expect(screen.getByTestId("ability-row")).toBeInTheDocument();
  });

  // --- spells-e4 Task 6: the Spells button opens the modal -------------------

  describe("Spells button", () => {
    interface SegmentOptions {
      actionType: ActionType;
      defaultExpanded?: boolean;
      showSpells?: boolean;
      onOpenSpells?: (castingTime: CastingTime | null) => void;
    }

    function renderSegment({ actionType, defaultExpanded = false, showSpells = true, onOpenSpells }: SegmentOptions) {
      return render(
        <ActionSegment
          segment={emptySegment({ actionType })}
          defaultExpanded={defaultExpanded}
          entriesById={entriesById}
          showAbilitiesHint={false}
          showSpells={showSpells}
          onOpenSpells={onOpenSpells}
        />,
      );
    }

    it("calls onOpenSpells with this segment's casting time", async () => {
      const onOpenSpells = vi.fn();
      renderSegment({ actionType: "BONUS_ACTION", onOpenSpells });

      await userEvent.click(screen.getByRole("button", { name: /spells/i }));

      expect(onOpenSpells).toHaveBeenCalledWith("BONUS_ACTION");
    });

    // ActionType has FREE_ACTION but CastingTime does not, and MINUTE/HOUR
    // spells belong to no segment at all. Opening Free Action unfiltered is
    // the only entry point those spells have.
    it("opens unfiltered from the Free Action segment", async () => {
      const onOpenSpells = vi.fn();
      renderSegment({ actionType: "FREE_ACTION", onOpenSpells });

      await userEvent.click(screen.getByRole("button", { name: /spells/i }));

      expect(onOpenSpells).toHaveBeenCalledWith(null);
    });

    // The segment header has its own click handler, so the button's
    // stopPropagation is load-bearing (R4): the segment stays expanded.
    it("clicking Spells does not toggle the segment", async () => {
      renderSegment({ actionType: "ACTION", defaultExpanded: true, onOpenSpells: vi.fn() });

      await userEvent.click(screen.getByRole("button", { name: /spells/i }));

      expect(screen.getByTestId("segment-chevron")).toBeInTheDocument();
      expect(screen.getByText("Abilities")).toBeInTheDocument();
    });

    it("hides the Spells button when showSpells is false", () => {
      renderSegment({ actionType: "ACTION", showSpells: false });

      expect(screen.queryByRole("button", { name: /spells/i })).toBeNull();
    });
  });

  // --- E2 sheet-parity Task 8: use counters ------------------------------------

  describe("use counters", () => {
    function counters(overrides: Partial<UseCounterContext> = {}): UseCounterContext {
      return {
        infoFor: () => undefined,
        usedFor: () => undefined,
        spend: vi.fn(),
        refund: vi.fn(),
        pendingKey: null,
        busy: false,
        ...overrides,
      };
    }

    it("resolves a row's hexagon max from maxUsesByKey, keyed by featureCounterKey", () => {
      const ability = featureRow({ id: 10 }, { featureId: 5, characterFeatId: null });
      const maxUsesByKey = new Map([[featureCounterKey(5, null), 3]]);
      render(
        <ActionSegment
          segment={emptySegment({ abilities: buildActionTree([ability]) })}
          defaultExpanded={true}
          entriesById={entriesById}
          showAbilitiesHint={false}
          showSpells
          maxUsesByKey={maxUsesByKey}
          counters={counters({ usedFor: (key) => (key === featureCounterKey(5, null) ? 1 : undefined) })}
        />,
      );

      expect(screen.getAllByTestId("use-hexagon")).toHaveLength(3);
    });

    it("wires the Use button's spend call through to the counters context", () => {
      const ability = featureRow({ id: 10, useCost: 1 }, { featureId: 5, characterFeatId: null });
      const maxUsesByKey = new Map([[featureCounterKey(5, null), 3]]);
      const spend = vi.fn();
      render(
        <ActionSegment
          segment={emptySegment({ abilities: buildActionTree([ability]) })}
          defaultExpanded={true}
          entriesById={entriesById}
          showAbilitiesHint={false}
          showSpells
          maxUsesByKey={maxUsesByKey}
          counters={counters({ spend })}
        />,
      );

      fireEvent.click(screen.getByTestId("use-button"));

      expect(spend).toHaveBeenCalledWith(featureCounterKey(5, null), 1);
    });

    it("gives only the designated row of a pooled Feature the hexagons, even with maxUsesByKey resolved", () => {
      const rows = [
        featureRow({ id: 10 }, { featureId: 5, characterFeatId: null }),
        featureRow({ id: 11 }, { featureId: 5, characterFeatId: null }),
      ];
      const maxUsesByKey = new Map([[featureCounterKey(5, null), 2]]);
      render(
        <ActionSegment
          segment={emptySegment({ abilities: buildActionTree(rows) })}
          defaultExpanded={true}
          entriesById={entriesById}
          showAbilitiesHint={false}
          showSpells
          maxUsesByKey={maxUsesByKey}
          counters={counters()}
        />,
      );

      // One pool, drawn once...
      expect(screen.getAllByTestId("use-hexagon")).toHaveLength(2);
      // ...but both rows can spend from it.
      expect(screen.getAllByTestId("use-button")).toHaveLength(2);
    });

    it("never gives an ITEM row a use counter, even if maxUsesByKey happened to carry a matching key", () => {
      const item = itemRow({ id: 950, weaponAttack: false }, { inventoryEntryId: 40 });
      render(
        <ActionSegment
          segment={emptySegment({ items: buildActionTree([item]) })}
          defaultExpanded={true}
          entriesById={entriesById}
          showAbilitiesHint={false}
          showSpells
          maxUsesByKey={new Map()}
          counters={counters()}
        />,
      );

      expect(screen.queryByTestId("use-hexagon")).not.toBeInTheDocument();
      expect(screen.queryByTestId("use-button")).not.toBeInTheDocument();
    });

    it("renders no hexagons or Use button when maxUsesByKey/counters are omitted (backward compatible default)", () => {
      const ability = featureRow({ id: 10 }, { featureId: 5, characterFeatId: null });
      render(
        <ActionSegment
          segment={emptySegment({ abilities: buildActionTree([ability]) })}
          defaultExpanded={true}
          entriesById={entriesById}
          showAbilitiesHint={false}
          showSpells
        />,
      );

      expect(screen.queryByTestId("use-hexagon")).not.toBeInTheDocument();
      expect(screen.queryByTestId("use-button")).not.toBeInTheDocument();
    });

    // Review round 2 (Important 2): ActionSegment doesn't own `busy` -- it
    // just has to carry it through to AbilityRow unmodified, alongside the
    // `infoFor` it computes itself.
    it("passes busy through to the Use button", () => {
      const ability = featureRow({ id: 10, useCost: 1 }, { featureId: 5, characterFeatId: null });
      const maxUsesByKey = new Map([[featureCounterKey(5, null), 3]]);
      render(
        <ActionSegment
          segment={emptySegment({ abilities: buildActionTree([ability]) })}
          defaultExpanded={true}
          entriesById={entriesById}
          showAbilitiesHint={false}
          showSpells
          maxUsesByKey={maxUsesByKey}
          counters={counters({ busy: true })}
        />,
      );

      expect(screen.getByTestId("use-button")).toBeDisabled();
    });
  });
});
