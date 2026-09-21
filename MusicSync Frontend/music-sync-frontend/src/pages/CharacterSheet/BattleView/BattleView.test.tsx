import { beforeEach, describe, expect, it, vi } from "vitest";
import { act, fireEvent, render, screen, waitFor, within } from "@testing-library/react";
import * as characterActionsModule from "@/hooks/useCharacterActions";
import * as characterSheetService from "@/services/characterSheetService";
import { makeAction, makeEntry, makeWeaponItem } from "@/test/itemFixtures";
import { makeSpell, makeSpellbookEntry } from "@/test/spellFixtures";
import { CharacterActionDTO, InventoryItemDTO } from "@/types/InventoryTypes";
import { ClassDTO, Spellbook, SpellbookClass } from "@/types/CharacterSheetTypes";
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
    action: makeAction({ id: 10, actionType: "ACTION" }),
    ...overrides,
  };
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
    classDefinitionId: 4,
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
  return render(<BattleView campaignId={1} characterId={7} userId={3} classes={[linkedClass()]} />);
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
    render(<BattleView campaignId={1} characterId={7} userId={3} classes={[linkedClass()]} />);
    expect(screen.getByTestId("action-segment-ACTION")).toBeInTheDocument();
    expect(screen.getByTestId("action-segment-BONUS_ACTION")).toBeInTheDocument();
    expect(screen.getByTestId("action-segment-REACTION")).toBeInTheDocument();
    expect(screen.getByTestId("action-segment-FREE_ACTION")).toBeInTheDocument();
  });

  it("expands Action on load and leaves the other three collapsed", () => {
    mockHook();
    render(<BattleView campaignId={1} characterId={7} userId={3} classes={[linkedClass()]} />);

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
    render(<BattleView campaignId={1} characterId={7} userId={3} classes={[linkedClass()]} />);
    await settle();

    for (const type of ["ACTION", "BONUS_ACTION", "REACTION", "FREE_ACTION"]) {
      const segment = within(screen.getByTestId(`action-segment-${type}`));
      expect(segment.getByRole("button", { name: "Spells" })).toBeInTheDocument();
    }
  });

  it("shows a loading state before any actions have loaded", () => {
    mockHook({ loading: true, actions: [] });
    render(<BattleView campaignId={1} characterId={7} userId={3} classes={[linkedClass()]} />);
    expect(screen.getByText("Loading actions...")).toBeInTheDocument();
    expect(screen.queryByTestId("action-segment-ACTION")).not.toBeInTheDocument();
  });

  it("shows an error instead of the segments", () => {
    mockHook({ error: "Failed to load actions." });
    render(<BattleView campaignId={1} characterId={7} userId={3} classes={[linkedClass()]} />);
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
        classes={[linkedClass({ classDefinitionId: null })]}
      />,
    );
    const action = within(screen.getByTestId("action-segment-ACTION"));
    expect(action.getByTestId("abilities-hint")).toBeInTheDocument();
  });

  it("does not show the hint when a class entry is linked to a campaign class", () => {
    mockHook({ actions: [] });
    render(<BattleView campaignId={1} characterId={7} userId={3} classes={[linkedClass()]} />);
    const action = within(screen.getByTestId("action-segment-ACTION"));
    expect(action.queryByTestId("abilities-hint")).not.toBeInTheDocument();
  });

  it("does not show the hint when the character has no class entries at all", () => {
    mockHook({ actions: [] });
    render(<BattleView campaignId={1} characterId={7} userId={3} classes={[]} />);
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

    render(<BattleView campaignId={1} characterId={7} userId={3} classes={[linkedClass()]} />);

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

    render(<BattleView campaignId={1} characterId={7} userId={3} classes={[linkedClass()]} />);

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
});
