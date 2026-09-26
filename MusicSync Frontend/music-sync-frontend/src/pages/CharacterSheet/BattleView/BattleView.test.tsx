import { beforeEach, describe, expect, it, vi } from "vitest";
import { act, fireEvent, render, screen, waitFor, within } from "@testing-library/react";
import * as characterActionsModule from "@/hooks/useCharacterActions";
import * as characterSheetService from "@/services/characterSheetService";
import { makeAction, makeEntry, makeWeaponItem } from "@/test/itemFixtures";
import { makeSpell, makeSpellbookEntry } from "@/test/spellFixtures";
import { buildCharacterDTO } from "@/test/characterSheetFixtures";
import { CharacterActionDTO, InventoryItemDTO } from "@/types/InventoryTypes";
import { CharacterDTO, ClassDTO, Spellbook, SpellbookClass } from "@/types/CharacterSheetTypes";
import BattleView from "./BattleView";

vi.mock("@/hooks/useCharacterActions");
// spells-e4 Task 6 R1: useSpellbook is deliberately NOT mocked -- the real
// hook runs against a mocked service, so these tests can count reads and
// prove the modal adds none of its own.
vi.mock("@/services/characterSheetService");

function featureRow(overrides: Partial<CharacterActionDTO> = {}): CharacterActionDTO {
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
    characterFeatId: null,
    featureUsed: 0,
    // A flat 2-use formula -- Task 8's resolveFeatureMaxUsesByKey resolves
    // the ACTUAL hexagon count off these fields now, not off the legacy
    // featureMaxUses above (kept only for the wire shape/back-compat).
    featureUsesSource: "FLAT",
    featureUsesFlat: 2,
    action: makeAction({ id: 10, actionType: "ACTION" }),
    ...overrides,
  };
}

// A full CharacterDTO, defaulting to the same linked Cleric class the old
// `classes` prop used to carry directly -- BattleView needs ability scores
// and class levels now (Task 8's uses-formula resolution), so it takes the
// whole character instead of just `classes`.
function character(overrides: Partial<CharacterDTO> = {}): CharacterDTO {
  return buildCharacterDTO({ classes: [linkedClass()], ...overrides });
}

function mockHook(overrides: Partial<ReturnType<typeof characterActionsModule.useCharacterActions>> = {}) {
  const value = {
    actions: [] as CharacterActionDTO[],
    entriesById: new Map<number, InventoryItemDTO>(),
    loading: false,
    error: null,
    reload: vi.fn().mockResolvedValue(undefined),
    ...overrides,
  };
  vi.mocked(characterActionsModule.useCharacterActions).mockReturnValue(value);
  return value;
}

function linkedClass(overrides: Partial<ClassDTO> = {}): ClassDTO {
  return {
    id: 4,
    classId: 4,
    className: "Cleric",
    hitDie: "D8",
    level: 5,
    spellcasting: [],
    ...overrides,
  };
}

function spellbookClass(overrides: Partial<SpellbookClass> = {}): SpellbookClass {
  return {
    classId: 4,
    className: "Cleric",
    spellcastingAbility: "WIS",
    spellcasting: null,
    budget: { maxCantrips: 3, maxSpells: 8, prepared: true },
    preparedCantrips: 0,
    preparedSpells: 0,
    ...overrides,
  };
}

function makeSpellbook(overrides: Partial<Spellbook> = {}): Spellbook {
  return {
    slots: { slotsByLevel: [4, 3, 2, 0, 0, 0, 0, 0, 0], pactSlots: null, pactSlotLevel: null },
    classes: [spellbookClass()],
    prepared: [],
    available: [],
    caster: true,
    ...overrides,
  };
}

beforeEach(() => {
  vi.resetAllMocks();
  // The bare vi.mock auto-mocks getErrorMessage too; give it the real
  // fallback behaviour so error text is asserted, not `undefined`.
  vi.mocked(characterSheetService.getErrorMessage).mockImplementation((_err, fallback) => fallback);
  // Default: a spellbook read that never settles, so the tests that aren't
  // about spells see the loading state (no Spells buttons) and no stray
  // state update lands outside act().
  vi.mocked(characterSheetService.getSpellbook).mockReturnValue(new Promise<Spellbook>(() => {}));
});

function renderBattleView() {
  return render(<BattleView campaignId={1} characterId={7} userId={3} character={character({ classes: [linkedClass()] })} />);
}

// Lets the (already-resolved or rejected) spellbook read land.
async function settle() {
  await act(async () => {});
}

function spellsButtonIn(type: string): HTMLElement {
  return within(screen.getByTestId(`action-segment-${type}`)).getByRole("button", { name: "Spells" });
}

describe("BattleView", () => {
  it("renders four segments, one per action type", () => {
    mockHook();
    render(<BattleView campaignId={1} characterId={7} userId={3} character={character({ classes: [linkedClass()] })} />);
    expect(screen.getByTestId("action-segment-ACTION")).toBeInTheDocument();
    expect(screen.getByTestId("action-segment-BONUS_ACTION")).toBeInTheDocument();
    expect(screen.getByTestId("action-segment-REACTION")).toBeInTheDocument();
    expect(screen.getByTestId("action-segment-FREE_ACTION")).toBeInTheDocument();
  });

  it("expands Action on load and leaves the other three collapsed", () => {
    mockHook();
    render(<BattleView campaignId={1} characterId={7} userId={3} character={character({ classes: [linkedClass()] })} />);

    const action = within(screen.getByTestId("action-segment-ACTION"));
    expect(action.getByText("Abilities")).toBeInTheDocument();

    for (const type of ["BONUS_ACTION", "REACTION", "FREE_ACTION"]) {
      const segment = within(screen.getByTestId(`action-segment-${type}`));
      expect(segment.queryByText("Abilities")).not.toBeInTheDocument();
    }
  });

  it("every segment still shows its header and Spells button when there are no actions at all", async () => {
    mockHook({ actions: [] });
    vi.mocked(characterSheetService.getSpellbook).mockResolvedValue(makeSpellbook({ caster: true }));
    render(<BattleView campaignId={1} characterId={7} userId={3} character={character({ classes: [linkedClass()] })} />);
    await settle();

    for (const type of ["ACTION", "BONUS_ACTION", "REACTION", "FREE_ACTION"]) {
      const segment = within(screen.getByTestId(`action-segment-${type}`));
      expect(segment.getByRole("button", { name: "Spells" })).toBeInTheDocument();
    }
  });

  it("shows a loading state before any actions have loaded", () => {
    mockHook({ loading: true, actions: [] });
    render(<BattleView campaignId={1} characterId={7} userId={3} character={character({ classes: [linkedClass()] })} />);
    expect(screen.getByText("Loading actions...")).toBeInTheDocument();
    expect(screen.queryByTestId("action-segment-ACTION")).not.toBeInTheDocument();
  });

  it("shows an error instead of the segments", () => {
    mockHook({ error: "Failed to load actions." });
    render(<BattleView campaignId={1} characterId={7} userId={3} character={character({ classes: [linkedClass()] })} />);
    expect(screen.getByText("Failed to load actions.")).toBeInTheDocument();
    expect(screen.queryByTestId("action-segment-ACTION")).not.toBeInTheDocument();
  });

  it("shows the no-class-abilities hint when the character has class entries but none are linked", () => {
    mockHook({ actions: [] });
    render(
      <BattleView
        campaignId={1}
        characterId={7}
        userId={3}
        character={character({ classes: [linkedClass({ classId: null })] })}
      />,
    );
    const action = within(screen.getByTestId("action-segment-ACTION"));
    expect(action.getByTestId("abilities-hint")).toBeInTheDocument();
  });

  it("does not show the hint when a class entry is linked to a campaign class", () => {
    mockHook({ actions: [] });
    render(<BattleView campaignId={1} characterId={7} userId={3} character={character({ classes: [linkedClass()] })} />);
    const action = within(screen.getByTestId("action-segment-ACTION"));
    expect(action.queryByTestId("abilities-hint")).not.toBeInTheDocument();
  });

  it("does not show the hint when the character has no class entries at all", () => {
    mockHook({ actions: [] });
    render(<BattleView campaignId={1} characterId={7} userId={3} character={character({ classes: [] })} />);
    const action = within(screen.getByTestId("action-segment-ACTION"));
    expect(action.queryByTestId("abilities-hint")).not.toBeInTheDocument();
  });

  it("passes actions and inventory through to the rows, end to end", () => {
    const sword = makeWeaponItem();
    const entry = makeEntry({ id: 31, catalogItem: sword });
    const attack: CharacterActionDTO = {
      sourceType: "ITEM",
      inventoryEntryId: 31,
      catalogItemId: sword.id,
      itemName: sword.name,
      featureId: null,
      featureName: null,
      featureMaxUses: null,
      featureRegainAt: null,
      classEntryId: null,
      className: null,
      action: sword.actions[0],
    };
    mockHook({ actions: [attack], entriesById: new Map([[31, entry]]) });

    render(<BattleView campaignId={1} characterId={7} userId={3} character={character({ classes: [linkedClass()] })} />);

    const action = within(screen.getByTestId("action-segment-ACTION"));
    expect(action.getByTestId("attack-name")).toHaveTextContent("Ember Longsword");
    expect(action.getByTestId("attack-mastery")).toHaveTextContent("Vex");
  });

  // The bug this task closes, exercised end to end through BattleView
  // rather than just the pure grouping utility: a Feature with two uses
  // that grants three actions must draw its counter once, as two
  // hexagons, not three times over.
  it("draws a Feature's use-counter once per Feature even when it grants several actions", () => {
    const rage = [
      featureRow({ action: makeAction({ id: 10, actionType: "ACTION" }) }),
      featureRow({ action: makeAction({ id: 11, actionType: "ACTION" }) }),
      featureRow({ action: makeAction({ id: 12, actionType: "ACTION" }) }),
    ];
    mockHook({ actions: rage });

    render(<BattleView campaignId={1} characterId={7} userId={3} character={character({ classes: [linkedClass()] })} />);

    const action = within(screen.getByTestId("action-segment-ACTION"));
    expect(action.getAllByTestId("ability-row")).toHaveLength(3);
    expect(action.getAllByTestId("use-hexagon")).toHaveLength(2);
  });

  // --- spells-e4 Task 6: the Spells modal ----------------------------------------

  describe("Spells buttons (R3)", () => {
    it("reads the spellbook once, for this character and user", async () => {
      mockHook();
      vi.mocked(characterSheetService.getSpellbook).mockResolvedValue(makeSpellbook());
      renderBattleView();
      await settle();

      expect(characterSheetService.getSpellbook).toHaveBeenCalledTimes(1);
      expect(characterSheetService.getSpellbook).toHaveBeenCalledWith(1, 7, 3);
    });

    it("hides every Spells button while the spellbook is loading", () => {
      mockHook();
      renderBattleView();

      expect(screen.getByTestId("action-segment-ACTION")).toBeInTheDocument();
      expect(screen.queryAllByRole("button", { name: "Spells" })).toHaveLength(0);
    });

    it("hides every Spells button for a non-caster", async () => {
      mockHook();
      vi.mocked(characterSheetService.getSpellbook).mockResolvedValue(makeSpellbook({ caster: false }));
      renderBattleView();
      await settle();

      expect(screen.getByTestId("action-segment-ACTION")).toBeInTheDocument();
      expect(screen.queryAllByRole("button", { name: "Spells" })).toHaveLength(0);
    });

    it("shows the Spells buttons for a caster", async () => {
      mockHook();
      vi.mocked(characterSheetService.getSpellbook).mockResolvedValue(makeSpellbook({ caster: true }));
      renderBattleView();
      await settle();

      expect(screen.getAllByRole("button", { name: "Spells" })).toHaveLength(4);
    });

    // Hiding them on a transient failure would silently remove spell access;
    // the modal is where the error and its Retry live.
    it("shows the Spells buttons when the spellbook failed to load, and the modal offers a Retry", async () => {
      mockHook();
      vi.mocked(characterSheetService.getSpellbook).mockRejectedValue(new Error("down"));
      vi.spyOn(console, "error").mockImplementation(() => {});
      renderBattleView();
      await settle();

      fireEvent.click(spellsButtonIn("ACTION"));
      expect(screen.getByText("Failed to load spellbook.")).toBeInTheDocument();

      vi.mocked(characterSheetService.getSpellbook).mockResolvedValue(makeSpellbook());
      fireEvent.click(screen.getByRole("button", { name: /retry/i }));
      await settle();

      expect(characterSheetService.getSpellbook).toHaveBeenCalledTimes(2);
      expect(screen.queryByText("Failed to load spellbook.")).toBeNull();
      expect(screen.getByTestId("spell-view")).toBeInTheDocument();
    });
  });

  // Review fix: the actions error replaces all four segments, but the
  // spellbook loads independently -- a failed actions read mustn't take
  // spell access with it.
  describe("Spells access when the actions fail to load", () => {
    it("shows a standalone Spells button for a caster, opening the modal unfiltered", async () => {
      mockHook({ error: "Failed to load actions." });
      vi.mocked(characterSheetService.getSpellbook).mockResolvedValue(makeSpellbook({ caster: true }));
      renderBattleView();
      await settle();

      expect(screen.getByText("Failed to load actions.")).toBeInTheDocument();
      const buttons = screen.getAllByRole("button", { name: "Spells" });
      expect(buttons).toHaveLength(1);

      fireEvent.click(buttons[0]);
      expect(screen.getAllByRole("heading", { name: "Spells" })).toHaveLength(1);
      expect(screen.getByLabelText(/casting time/i)).toHaveValue("");
    });

    it("shows no Spells button for a non-caster", async () => {
      mockHook({ error: "Failed to load actions." });
      vi.mocked(characterSheetService.getSpellbook).mockResolvedValue(makeSpellbook({ caster: false }));
      renderBattleView();
      await settle();

      expect(screen.getByText("Failed to load actions.")).toBeInTheDocument();
      expect(screen.queryAllByRole("button", { name: "Spells" })).toHaveLength(0);
    });

    it("shows no Spells button while the spellbook is still loading", () => {
      mockHook({ error: "Failed to load actions." });
      renderBattleView();

      expect(screen.getByText("Failed to load actions.")).toBeInTheDocument();
      expect(screen.queryAllByRole("button", { name: "Spells" })).toHaveLength(0);
    });
  });

  describe("the Spells modal (R1, R11)", () => {
    const sacredFlame = makeSpellbookEntry({
      spell: makeSpell({ id: 11, name: "Sacred Flame", level: 0, castingTime: "ACTION" }),
      classId: 4,
      className: "Cleric",
      prepared: true,
    });
    const healingWord = makeSpellbookEntry({
      spell: makeSpell({ id: 12, name: "Healing Word", level: 1, castingTime: "BONUS_ACTION" }),
      classId: 4,
      className: "Cleric",
      prepared: true,
    });
    const caster = makeSpellbook({
      available: [sacredFlame, healingWord],
      prepared: [sacredFlame, healingWord],
    });

    it("opens pre-filtered to the clicked segment's casting time", async () => {
      mockHook();
      vi.mocked(characterSheetService.getSpellbook).mockResolvedValue(caster);
      renderBattleView();
      await settle();

      fireEvent.click(spellsButtonIn("BONUS_ACTION"));

      const view = screen.getByTestId("spell-view");
      expect(within(view).getByText("Healing Word")).toBeInTheDocument();
      expect(within(view).queryByText("Sacred Flame")).toBeNull();
      expect(screen.getByLabelText(/casting time/i)).toHaveValue("BONUS_ACTION");
    });

    it("opens unfiltered from Free Action", async () => {
      mockHook();
      vi.mocked(characterSheetService.getSpellbook).mockResolvedValue(caster);
      renderBattleView();
      await settle();

      fireEvent.click(spellsButtonIn("FREE_ACTION"));

      const view = screen.getByTestId("spell-view");
      expect(within(view).getByText("Healing Word")).toBeInTheDocument();
      expect(within(view).getByText("Sacred Flame")).toBeInTheDocument();
    });

    it("renders one modal, and re-seeds its filter on each open", async () => {
      mockHook();
      vi.mocked(characterSheetService.getSpellbook).mockResolvedValue(caster);
      renderBattleView();
      await settle();

      fireEvent.click(spellsButtonIn("ACTION"));
      expect(screen.getAllByRole("heading", { name: "Spells" })).toHaveLength(1);
      expect(screen.getByLabelText(/casting time/i)).toHaveValue("ACTION");

      fireEvent.click(screen.getByRole("button", { name: /close/i }));
      expect(screen.queryByRole("heading", { name: "Spells" })).toBeNull();

      fireEvent.click(spellsButtonIn("REACTION"));
      expect(screen.getAllByRole("heading", { name: "Spells" })).toHaveLength(1);
      expect(screen.getByLabelText(/casting time/i)).toHaveValue("REACTION");
    });

    // R1: one useSpellbook instance, in BattleView. The modal reads the one
    // it's handed, so opening it -- however often -- never fetches again.
    it("makes no second spellbook read when the modal opens, however often", async () => {
      mockHook();
      vi.mocked(characterSheetService.getSpellbook).mockResolvedValue(caster);
      renderBattleView();
      await settle();
      expect(characterSheetService.getSpellbook).toHaveBeenCalledTimes(1);

      for (let i = 0; i < 2; i++) {
        fireEvent.click(spellsButtonIn("ACTION"));
        await settle();
        expect(screen.getByTestId("spell-view")).toBeInTheDocument();
        fireEvent.click(screen.getByRole("button", { name: /close/i }));
        await settle();
      }

      expect(characterSheetService.getSpellbook).toHaveBeenCalledTimes(1);
    });

    // The only extra read is the hook's own reconcile after a write -- and
    // the modal's two panes see the same (shared) state the whole way.
    it("only re-reads for the hook's reconcile after a write, and both panes share its state", async () => {
      mockHook();
      const bless = makeSpellbookEntry({
        spell: makeSpell({ id: 13, name: "Bless", level: 1, castingTime: "ACTION" }),
        classId: 4,
        className: "Cleric",
        prepared: false,
      });
      const before = makeSpellbook({ available: [bless], prepared: [] });
      const blessHeld = { ...bless, prepared: true };
      const after = makeSpellbook({
        available: [blessHeld],
        prepared: [blessHeld],
        classes: [spellbookClass({ preparedSpells: 1 })],
      });
      vi.mocked(characterSheetService.getSpellbook).mockResolvedValueOnce(before).mockResolvedValueOnce(after);
      vi.mocked(characterSheetService.prepareSpell).mockResolvedValue(undefined);
      renderBattleView();
      await settle();

      fireEvent.click(spellsButtonIn("FREE_ACTION"));
      fireEvent.click(screen.getByRole("button", { name: /spell selection/i }));
      fireEvent.click(screen.getByRole("button", { name: "Prepare Bless" }));
      await waitFor(() => expect(characterSheetService.getSpellbook).toHaveBeenCalledTimes(2));
      await settle();

      expect(characterSheetService.prepareSpell).toHaveBeenCalledWith(1, 7, 13, 3, 4);
      fireEvent.click(screen.getByRole("button", { name: /spell view/i }));
      expect(within(screen.getByTestId("spell-view")).getByText("Bless")).toBeInTheDocument();

      fireEvent.click(screen.getByRole("button", { name: /close/i }));
      fireEvent.click(spellsButtonIn("ACTION"));
      await settle();
      expect(characterSheetService.getSpellbook).toHaveBeenCalledTimes(2);
    });
  });

  // --- E2 sheet-parity Task 8: use counters that spend -------------------------

  describe("use counters", () => {
    // The task brief's acceptance case: Rage's useRows, resolved through the
    // real classes/levelBasisFor pipeline (not a mocked maxUsesByKey), show
    // 4 hexagons at class entry level 6. Minor B: a second class entry
    // (Cleric 3) makes total character level (9) differ from the Barbarian
    // entry's own level (6), so this at least exercises a multiclass
    // character rather than a single-class one where the two numbers
    // coincide. The next test below is the one that actually DISCRIMINATES
    // a classEntryId join from a total-level fallback (9 still falls in the
    // same useRows tier as 6 here, so this case alone doesn't prove it).
    it("resolves Rage's useRows through levelBasisFor -- 4 hexagons at class entry level 6, total level 9", () => {
      const barbarian = linkedClass({ id: 9, classId: 9, className: "Barbarian", hitDie: "D12", level: 6 });
      const cleric = linkedClass({ id: 4, classId: 4, className: "Cleric", hitDie: "D8", level: 3 });
      const rage = featureRow({
        classEntryId: 9,
        featureMaxUses: null,
        featureUsesSource: undefined,
        featureUsesFlat: undefined,
        featureUseRows: [
          { level: 1, maxUses: 2 },
          { level: 3, maxUses: 3 },
          { level: 6, maxUses: 4 },
          { level: 17, maxUses: 6 },
          { level: 20, maxUses: null },
        ],
      });
      mockHook({ actions: [rage] });

      render(
        <BattleView
          campaignId={1}
          characterId={7}
          userId={3}
          character={character({ classes: [barbarian, cleric] })}
        />,
      );

      const action = within(screen.getByTestId("action-segment-ACTION"));
      // At total level 9, the level-6 tier is still the eligible one, same
      // as at the Barbarian entry's own level 6 -- so this alone doesn't
      // discriminate. See "actually diverges" below for the case that does.
      expect(action.getAllByTestId("use-hexagon")).toHaveLength(4);
    });

    // The genuinely discriminating case: total level (6 + 11 = 17) crosses
    // into the useRows' level-17 tier (6 max uses), while the Barbarian
    // entry's OWN level stays 6 (level-6 tier, 4 max uses). A join on
    // classEntryId resolves to 4; a bug that used total level instead would
    // resolve to 6.
    it("stays at 4 hexagons (entry level 6) even when total level (17) would resolve to a different tier", () => {
      const barbarian = linkedClass({ id: 9, classId: 9, className: "Barbarian", hitDie: "D12", level: 6 });
      const cleric = linkedClass({ id: 4, classId: 4, className: "Cleric", hitDie: "D8", level: 11 });
      const rage = featureRow({
        classEntryId: 9,
        featureMaxUses: null,
        featureUsesSource: undefined,
        featureUsesFlat: undefined,
        featureUseRows: [
          { level: 1, maxUses: 2 },
          { level: 3, maxUses: 3 },
          { level: 6, maxUses: 4 },
          { level: 17, maxUses: 6 },
          { level: 20, maxUses: null },
        ],
      });
      mockHook({ actions: [rage] });

      render(
        <BattleView
          campaignId={1}
          characterId={7}
          userId={3}
          character={character({ classes: [barbarian, cleric] })}
        />,
      );

      const action = within(screen.getByTestId("action-segment-ACTION"));
      expect(action.getAllByTestId("use-hexagon")).toHaveLength(4);
    });

    it("shows Short rest and Long rest buttons but no Dawn button", () => {
      mockHook();
      renderBattleView();

      expect(screen.getByRole("button", { name: "Short rest" })).toBeInTheDocument();
      expect(screen.getByRole("button", { name: "Long rest" })).toBeInTheDocument();
      // Deliberate choice (task brief): DAWN counters exist on the wire, but
      // the UI only offers the two common rests.
      expect(screen.queryByRole("button", { name: /dawn/i })).not.toBeInTheDocument();
    });

    it("Long rest POSTs LONG_REST and re-fetches actions once it resolves", async () => {
      const reload = vi.fn().mockResolvedValue(undefined);
      mockHook({ actions: [featureRow({ featureRegainAt: "LONG_REST" })], reload });
      vi.mocked(characterSheetService.postRest).mockResolvedValue({ cleared: 1 });
      renderBattleView();

      fireEvent.click(screen.getByRole("button", { name: "Long rest" }));

      await waitFor(() =>
        expect(characterSheetService.postRest).toHaveBeenCalledWith(1, 7, 3, "LONG_REST"),
      );
      await waitFor(() => expect(reload).toHaveBeenCalled());
    });

    it("Short rest POSTs SHORT_REST", async () => {
      mockHook({ actions: [featureRow({ featureRegainAt: "SHORT_REST" })] });
      vi.mocked(characterSheetService.postRest).mockResolvedValue({ cleared: 1 });
      renderBattleView();

      fireEvent.click(screen.getByRole("button", { name: "Short rest" }));

      await waitFor(() =>
        expect(characterSheetService.postRest).toHaveBeenCalledWith(1, 7, 3, "SHORT_REST"),
      );
    });

    // The rest → spellbook handoff design point for Task 9: a rest also
    // clears spell-effect counters, which live in the spellbook payload, not
    // here -- so BattleView wires useUseState's onRestCompleted to the SAME
    // useSpellbook instance's reload, already in scope for the Spells modal.
    it("a successful rest also triggers a spellbook re-read", async () => {
      mockHook({ actions: [featureRow({ featureRegainAt: "LONG_REST" })] });
      vi.mocked(characterSheetService.getSpellbook).mockResolvedValue(makeSpellbook());
      vi.mocked(characterSheetService.postRest).mockResolvedValue({ cleared: 1 });
      renderBattleView();
      await settle();
      expect(characterSheetService.getSpellbook).toHaveBeenCalledTimes(1);

      fireEvent.click(screen.getByRole("button", { name: "Long rest" }));
      await waitFor(() => expect(characterSheetService.postRest).toHaveBeenCalledTimes(1));
      await settle();

      expect(characterSheetService.getSpellbook).toHaveBeenCalledTimes(2);
    });

    it("does not trigger a spellbook re-read when the rest request fails", async () => {
      mockHook({ actions: [featureRow({ featureRegainAt: "LONG_REST" })] });
      vi.mocked(characterSheetService.getSpellbook).mockResolvedValue(makeSpellbook());
      vi.mocked(characterSheetService.postRest).mockRejectedValue(new Error("down"));
      vi.spyOn(console, "error").mockImplementation(() => {});
      renderBattleView();
      await settle();
      expect(characterSheetService.getSpellbook).toHaveBeenCalledTimes(1);

      fireEvent.click(screen.getByRole("button", { name: "Long rest" }));
      await waitFor(() => expect(characterSheetService.postRest).toHaveBeenCalledTimes(1));
      await settle();

      expect(characterSheetService.getSpellbook).toHaveBeenCalledTimes(1);
    });

    it("the Use button spends through to putUseState with the absolute new used value", async () => {
      mockHook({ actions: [featureRow({ action: makeAction({ id: 10, actionType: "ACTION", useCost: 1 }) })] });
      vi.mocked(characterSheetService.putUseState).mockResolvedValue({ used: 1 });
      renderBattleView();

      const action = within(screen.getByTestId("action-segment-ACTION"));
      fireEvent.click(action.getByTestId("use-button"));

      await waitFor(() =>
        expect(characterSheetService.putUseState).toHaveBeenCalledWith(1, 7, 3, {
          featureId: 5,
          characterFeatId: null,
          used: 1,
        }),
      );
    });

    // --- Review round 2 (Important 2): consume busy/pendingKey/error in the UI --

    it("double-clicking Use sends exactly one PUT and disables the button while pending", async () => {
      let resolveWrite: (v: { used: number }) => void = () => {};
      vi.mocked(characterSheetService.putUseState).mockReturnValue(
        new Promise((r) => {
          resolveWrite = r;
        }),
      );
      mockHook({ actions: [featureRow({ action: makeAction({ id: 10, actionType: "ACTION", useCost: 1 }) })] });
      renderBattleView();

      const action = within(screen.getByTestId("action-segment-ACTION"));
      const useButton = action.getByTestId("use-button");
      fireEvent.click(useButton);
      fireEvent.click(useButton);

      expect(characterSheetService.putUseState).toHaveBeenCalledTimes(1);
      expect(useButton).toBeDisabled();

      await act(async () => resolveWrite({ used: 1 }));
    });

    it("disables the rest buttons while a spend is in flight", async () => {
      vi.mocked(characterSheetService.putUseState).mockReturnValue(new Promise(() => {}));
      mockHook({ actions: [featureRow({ action: makeAction({ id: 10, actionType: "ACTION", useCost: 1 }) })] });
      renderBattleView();

      const action = within(screen.getByTestId("action-segment-ACTION"));
      fireEvent.click(action.getByTestId("use-button"));

      expect(screen.getByRole("button", { name: "Short rest" })).toBeDisabled();
      expect(screen.getByRole("button", { name: "Long rest" })).toBeDisabled();
    });

    it("shows a spend failure's error text near the rest buttons", async () => {
      vi.mocked(characterSheetService.putUseState).mockRejectedValue(new Error("nope"));
      vi.mocked(characterSheetService.getErrorMessage).mockImplementation((_err, fallback) => fallback);
      vi.spyOn(console, "error").mockImplementation(() => {});
      mockHook({ actions: [featureRow({ action: makeAction({ id: 10, actionType: "ACTION", useCost: 1 }) })] });
      renderBattleView();

      const action = within(screen.getByTestId("action-segment-ACTION"));
      fireEvent.click(action.getByTestId("use-button"));

      await waitFor(() => expect(screen.getByText("Failed to update this counter.")).toBeInTheDocument());
    });

    // Interleaving (a), exercised end to end: with a spend in flight, the
    // rest button disables (see above) AND -- the useUseState hook test
    // "resolves false and never POSTs when a spend is already in flight"
    // proves the GUARD independently of the UI -- so together, neither the
    // disabled button nor a hypothetical bypass of it can reach postRest.
    // Confirms the wiring here: no POST, and (since reload/book.reload now
    // live INSIDE onRestCompleted, only called when the rest actually ran)
    // no reload either. The old code called reload() unconditionally after
    // `counters.rest(...)`, so a GET could race the still-in-flight PUT and
    // reseed a stale value over it.
    it("does not POST rest or reload actions while a spend is in flight (rest button disabled)", async () => {
      vi.mocked(characterSheetService.putUseState).mockReturnValue(new Promise(() => {}));
      const reload = vi.fn().mockResolvedValue(undefined);
      mockHook({
        actions: [featureRow({ action: makeAction({ id: 10, actionType: "ACTION", useCost: 1 }) })],
        reload,
      });
      renderBattleView();

      const action = within(screen.getByTestId("action-segment-ACTION"));
      fireEvent.click(action.getByTestId("use-button"));

      // fireEvent.click on a disabled button is a no-op in jsdom, matching
      // real browser behavior -- this asserts the end state (nothing fired),
      // not that this click specifically triggered the guard.
      fireEvent.click(screen.getByRole("button", { name: "Long rest" }));
      await settle();

      expect(characterSheetService.postRest).not.toHaveBeenCalled();
      expect(reload).not.toHaveBeenCalled();
    });
  });
});
