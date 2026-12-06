import { describe, expect, it, vi } from "vitest";
import { fireEvent, render, screen, within } from "@testing-library/react";
import { UseSpellbookResult } from "@/hooks/useSpellbook";
import { spellEffectCounterKey } from "@/hooks/useUseState";
import { makeGrantedSpell, makeSpell, makeSpellbookEntry } from "@/test/spellFixtures";
import { Spellbook, SpellbookClass, SpellbookEntry } from "@/types/CharacterSheetTypes";
import { UseCounterActions } from "@/pages/CharacterSheet/BattleView/AbilityRow";
import { CastingTime } from "@/types/SpellsTypes";
import SpellsModal from "@/pages/CharacterSheet/Spells/SpellsModal";

// Same local factories as the other Spells view tests -- a whole Spellbook
// fixture is specific to the tests that need one.
function makeClass(overrides: Partial<SpellbookClass> = {}): SpellbookClass {
  return {
    classId: 1,
    className: "Wizard",
    spellcastingAbility: "INT",
    spellcasting: null,
    budget: { maxCantrips: 4, maxSpells: 9, prepared: true },
    preparedCantrips: 0,
    preparedSpells: 0,
    ...overrides,
  };
}

function makeSpellbook(overrides: Partial<Spellbook> = {}): Spellbook {
  return {
    slots: { slotsByLevel: [4, 3, 2, 0, 0, 0, 0, 0, 0], pactSlots: null, pactSlotLevel: null },
    classes: [makeClass()],
    prepared: [],
    available: [],
    caster: true,
    ...overrides,
  };
}

// A1: a prepared spell sits in BOTH `available` (prepared: true) and `prepared`.
function held(entry: SpellbookEntry): SpellbookEntry {
  return { ...entry, prepared: true };
}

// R1: the modal never calls useSpellbook -- it's handed the one instance
// BattleView owns. This is that hook's result, faked.
function makeBook(overrides: Partial<UseSpellbookResult> = {}): UseSpellbookResult {
  return {
    spellbook: makeSpellbook(),
    loading: false,
    error: null,
    pendingSpellId: null,
    prepareSpell: vi.fn().mockResolvedValue(undefined),
    unprepareSpell: vi.fn().mockResolvedValue(undefined),
    reload: vi.fn().mockResolvedValue(undefined),
    ...overrides,
  };
}

const fireball = held(
  makeSpellbookEntry({ spell: makeSpell({ id: 1, name: "Fireball", level: 3, castingTime: "ACTION" }) }),
);
const healingWord = held(
  makeSpellbookEntry({ spell: makeSpell({ id: 2, name: "Healing Word", level: 1, castingTime: "BONUS_ACTION" }) }),
);
const twoPrepared = makeSpellbook({ available: [fireball, healingWord], prepared: [fireball, healingWord] });

function renderModal(
  book: UseSpellbookResult,
  initialCastingTime: CastingTime | null = null,
  counters?: UseCounterActions,
) {
  const onClose = vi.fn();
  const utils = render(
    <SpellsModal book={book} initialCastingTime={initialCastingTime} onClose={onClose} counters={counters} />,
  );
  return { ...utils, onClose };
}

function paneButton(name: RegExp) {
  return screen.getByRole("button", { name });
}

describe("SpellsModal", () => {
  it("has a visible Spells heading", () => {
    renderModal(makeBook());
    expect(screen.getByRole("heading", { name: "Spells" })).toBeInTheDocument();
  });

  it("opens on the Spell View with the initial casting time pre-applied to the filter", () => {
    renderModal(makeBook({ spellbook: twoPrepared }), "BONUS_ACTION");

    expect(paneButton(/spell view/i)).toHaveAttribute("aria-pressed", "true");
    expect(paneButton(/spell selection/i)).toHaveAttribute("aria-pressed", "false");
    const view = screen.getByTestId("spell-view");
    expect(within(view).getByText("Healing Word")).toBeInTheDocument();
    expect(within(view).queryByText("Fireball")).toBeNull();
    expect(screen.getByLabelText(/casting time/i)).toHaveValue("BONUS_ACTION");
  });

  it("opens unfiltered when the initial casting time is null", () => {
    renderModal(makeBook({ spellbook: twoPrepared }), null);

    const view = screen.getByTestId("spell-view");
    expect(within(view).getByText("Healing Word")).toBeInTheDocument();
    expect(within(view).getByText("Fireball")).toBeInTheDocument();
    expect(screen.getByLabelText(/casting time/i)).toHaveValue("");
  });

  it("switches to the Selection view and back, and the filters survive the switch", () => {
    renderModal(makeBook({ spellbook: twoPrepared }), null);
    fireEvent.change(screen.getByLabelText(/name/i), { target: { value: "heal" } });

    fireEvent.click(paneButton(/spell selection/i));
    expect(screen.getByTestId("spell-selection-view")).toBeInTheDocument();
    expect(screen.queryByTestId("spell-view")).toBeNull();
    expect(paneButton(/spell selection/i)).toHaveAttribute("aria-pressed", "true");
    expect(screen.getByLabelText(/name/i)).toHaveValue("heal");
    const chosen = screen.getByTestId("selection-chosen");
    expect(within(chosen).getByText("Healing Word")).toBeInTheDocument();
    expect(within(chosen).queryByText("Fireball")).toBeNull();

    fireEvent.click(paneButton(/spell view/i));
    expect(screen.getByLabelText(/name/i)).toHaveValue("heal");
    const view = screen.getByTestId("spell-view");
    expect(within(view).getByText("Healing Word")).toBeInTheDocument();
    expect(within(view).queryByText("Fireball")).toBeNull();
  });

  it("keeps an expanded row expanded across a pane switch", () => {
    renderModal(makeBook({ spellbook: twoPrepared }), null);
    fireEvent.click(screen.getByRole("button", { name: "Fireball" }));
    expect(screen.getByRole("button", { name: "Fireball" })).toHaveAttribute("aria-expanded", "true");

    fireEvent.click(paneButton(/spell selection/i));
    expect(screen.getByRole("button", { name: "Fireball" })).toHaveAttribute("aria-expanded", "true");

    fireEvent.click(paneButton(/spell view/i));
    expect(screen.getByRole("button", { name: "Fireball" })).toHaveAttribute("aria-expanded", "true");
    expect(screen.getByRole("button", { name: "Healing Word" })).toHaveAttribute("aria-expanded", "false");
  });

  it("names the class in the empty state when a caster has nothing on any list", () => {
    renderModal(makeBook({ spellbook: makeSpellbook({ classes: [makeClass({ className: "Wizard" })] }) }));
    fireEvent.click(paneButton(/spell selection/i));

    expect(screen.getByTestId("selection-empty")).toHaveTextContent(/Wizard/);
    // R7: the pane still renders under the message.
    expect(screen.getByTestId("spell-selection-view")).toBeInTheDocument();
  });

  it("does not show the empty state when a filter merely hides everything", () => {
    const shield = makeSpellbookEntry({ spell: makeSpell({ id: 3, name: "Shield", level: 1 }) });
    renderModal(makeBook({ spellbook: makeSpellbook({ available: [shield] }) }));
    fireEvent.click(paneButton(/spell selection/i));
    fireEvent.change(screen.getByLabelText(/name/i), { target: { value: "zzz" } });

    expect(screen.queryByTestId("selection-empty")).toBeNull();
  });

  describe("selected class (R6)", () => {
    const wizard = makeClass({ classId: 1, className: "Wizard" });
    const cleric = makeClass({ classId: 2, className: "Cleric" });

    it("defaults to the first class", () => {
      renderModal(makeBook({ spellbook: makeSpellbook({ classes: [wizard, cleric] }) }));
      fireEvent.click(paneButton(/spell selection/i));
      expect(screen.getByRole("combobox", { name: /class/i })).toHaveValue("1");
    });

    it("follows the class switch", () => {
      renderModal(makeBook({ spellbook: makeSpellbook({ classes: [wizard, cleric] }) }));
      fireEvent.click(paneButton(/spell selection/i));
      fireEvent.change(screen.getByRole("combobox", { name: /class/i }), { target: { value: "2" } });
      expect(screen.getByRole("combobox", { name: /class/i })).toHaveValue("2");
      expect(screen.getByTestId("selection-empty")).toHaveTextContent(/Cleric/);
    });

    it("resets to the first class when a reload drops the selected one", () => {
      const druid = makeClass({ classId: 3, className: "Druid" });
      const { rerender, onClose } = renderModal(
        makeBook({ spellbook: makeSpellbook({ classes: [wizard, cleric] }) }),
      );
      fireEvent.click(paneButton(/spell selection/i));
      fireEvent.change(screen.getByRole("combobox", { name: /class/i }), { target: { value: "2" } });

      rerender(
        <SpellsModal
          book={makeBook({ spellbook: makeSpellbook({ classes: [druid, wizard] }) })}
          initialCastingTime={null}
          onClose={onClose}
        />,
      );

      expect(screen.getByRole("combobox", { name: /class/i })).toHaveValue("3");
    });
  });

  it("prepares through the book it was handed, with the selected class", () => {
    const shield = makeSpellbookEntry({ spell: makeSpell({ id: 3, name: "Shield", level: 1 }) });
    const book = makeBook({ spellbook: makeSpellbook({ available: [shield] }) });
    renderModal(book);
    fireEvent.click(paneButton(/spell selection/i));

    fireEvent.click(screen.getByRole("button", { name: "Prepare Shield" }));

    expect(book.prepareSpell).toHaveBeenCalledWith(3, 1);
  });

  it("unprepares through the book it was handed, with the entry's own class", () => {
    const book = makeBook({ spellbook: twoPrepared });
    renderModal(book);
    fireEvent.click(paneButton(/spell selection/i));

    fireEvent.click(screen.getByRole("button", { name: "Unprepare Fireball" }));

    expect(book.unprepareSpell).toHaveBeenCalledWith(1, 1);
  });

  describe("loading and error states (R8)", () => {
    it("shows a loading message while the spellbook hasn't loaded", () => {
      renderModal(makeBook({ spellbook: null, loading: true }));
      expect(screen.getByText(/loading spells/i)).toBeInTheDocument();
      expect(screen.queryByTestId("spell-view")).toBeNull();
    });

    it("shows the hook's error with a Retry that reloads", () => {
      const book = makeBook({ spellbook: null, error: "Failed to load spellbook." });
      renderModal(book);

      expect(screen.getByText("Failed to load spellbook.")).toBeInTheDocument();
      fireEvent.click(screen.getByRole("button", { name: /retry/i }));
      expect(book.reload).toHaveBeenCalledTimes(1);
    });

    it("keeps showing the spellbook under a write error", () => {
      renderModal(makeBook({ spellbook: twoPrepared, error: "Failed to change this spell." }));

      expect(screen.getByText("Failed to change this spell.")).toBeInTheDocument();
      expect(screen.getByRole("button", { name: /retry/i })).toBeInTheDocument();
      expect(within(screen.getByTestId("spell-view")).getByText("Fireball")).toBeInTheDocument();
    });
  });

  it("calls onClose from the close button", () => {
    const { onClose } = renderModal(makeBook());
    fireEvent.click(screen.getByRole("button", { name: /close/i }));
    expect(onClose).toHaveBeenCalledTimes(1);
  });

  // E2 sheet-parity Task 9: `counters` reaches the Selection view's Granted
  // section, so a LIMITED grant's Use button spends through the exact same
  // useUseState instance BattleView owns for every other counter.
  it("threads counters through to the Selection view's Granted section", () => {
    const limited = makeGrantedSpell({ spellEffectId: 9, accessType: "LIMITED", maxUses: 1, used: 0 });
    const spend = vi.fn();
    const counters: UseCounterActions = {
      usedFor: () => undefined,
      spend,
      refund: vi.fn(),
      pendingKey: null,
      busy: false,
    };
    const book = makeBook({ spellbook: makeSpellbook({ granted: [limited] }) });
    renderModal(book, null, counters);
    fireEvent.click(paneButton(/spell selection/i));

    fireEvent.click(within(screen.getByTestId("selection-granted")).getByTestId("granted-use"));
    expect(spend).toHaveBeenCalledWith(spellEffectCounterKey(9, null), limited.useCost);
  });
});
