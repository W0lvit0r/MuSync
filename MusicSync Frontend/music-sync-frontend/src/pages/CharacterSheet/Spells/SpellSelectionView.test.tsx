import { afterEach, describe, expect, it, vi } from "vitest";
import { fireEvent, render, screen, within } from "@testing-library/react";
import { makeGrantedSpell, makeSpell, makeSpellbookEntry } from "@/test/spellFixtures";
import { Spellbook, SpellbookClass, SpellbookEntry } from "@/types/CharacterSheetTypes";
import { UseCounterActions } from "@/pages/CharacterSheet/BattleView/AbilityRow";
import { grantedCounterKey, spellEffectCounterKey } from "@/hooks/useUseState";
import { EMPTY_SPELL_FILTERS, SpellFilters } from "./spellsUtils";
import SpellSelectionView from "./SpellSelectionView";

// Same local factories as SpellView.test.tsx -- a whole Spellbook fixture is
// specific to the tests that need one (Task 2 rulings R6).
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

const wizard = makeClass({ classId: 1, className: "Wizard" });
const sorcerer = makeClass({
  classId: 2,
  className: "Sorcerer",
  spellcastingAbility: "CHA",
  budget: { maxCantrips: 4, maxSpells: 6, prepared: false },
});

// A1: a prepared spell sits in BOTH `available` (prepared: true) and
// `prepared`. This helper builds that pair so no test forgets the first half.
function preparedPair(entry: SpellbookEntry): { available: SpellbookEntry; prepared: SpellbookEntry } {
  const held = { ...entry, prepared: true };
  return { available: held, prepared: held };
}

interface RenderOptions {
  spellbook: Spellbook;
  selectedClassId?: number | null;
  filters?: SpellFilters;
  expandedIds?: ReadonlySet<string>;
  pendingSpellId?: number | null;
  counters?: UseCounterActions;
}

function renderView({
  spellbook,
  selectedClassId = 1,
  filters = EMPTY_SPELL_FILTERS,
  expandedIds = new Set<string>(),
  pendingSpellId = null,
  counters,
}: RenderOptions) {
  const handlers = {
    onSelectClass: vi.fn(),
    onToggleExpand: vi.fn(),
    onPrepare: vi.fn(),
    onUnprepare: vi.fn(),
  };
  const utils = render(
    <SpellSelectionView
      spellbook={spellbook}
      filters={filters}
      selectedClassId={selectedClassId}
      expandedIds={expandedIds}
      pendingSpellId={pendingSpellId}
      counters={counters}
      {...handlers}
    />,
  );
  return { ...utils, ...handlers };
}

// Task 9: a fake UseCounterActions, same shape ActionSegment.test.tsx's own
// `counters()` factory builds for AbilityRow's use-counter tests.
function fakeCounters(overrides: Partial<UseCounterActions> = {}): UseCounterActions {
  return {
    usedFor: () => undefined,
    spend: vi.fn(),
    refund: vi.fn(),
    pendingKey: null,
    busy: false,
    ...overrides,
  };
}

function rowFor(container: HTMLElement, spellName: string): HTMLElement {
  const row = within(container)
    .getAllByTestId("spell-row")
    .find((candidate) => within(candidate).queryByText(spellName));
  if (!row) throw new Error(`no row for ${spellName}`);
  return row;
}

afterEach(() => {
  vi.restoreAllMocks();
});

describe("SpellSelectionView", () => {
  describe("groups (R1)", () => {
    it("renders available spells on the left and chosen ones on the right, each segmented by level", () => {
      const light = makeSpellbookEntry({ spell: makeSpell({ id: 1, name: "Light", level: 0 }) });
      const shield = makeSpellbookEntry({ spell: makeSpell({ id: 2, name: "Shield", level: 1 }) });
      const fireball = makeSpellbookEntry({ spell: makeSpell({ id: 3, name: "Fireball", level: 3 }) });
      const held = preparedPair(makeSpellbookEntry({ spell: makeSpell({ id: 4, name: "Mage Armor", level: 1 }) }));
      const spellbook = makeSpellbook({
        available: [light, shield, fireball, held.available],
        prepared: [held.prepared],
      });

      renderView({ spellbook });

      const available = screen.getByTestId("selection-available");
      const chosen = screen.getByTestId("selection-chosen");
      expect(within(available).getByRole("heading", { name: "Available" })).toBeInTheDocument();
      expect(within(available).getByText("Cantrips")).toBeInTheDocument();
      expect(within(available).getByText("Level 1")).toBeInTheDocument();
      expect(within(available).getByText("Level 3")).toBeInTheDocument();
      expect(within(chosen).getByText("Level 1")).toBeInTheDocument();
      expect(within(chosen).getByText("Mage Armor")).toBeInTheDocument();
      expect(within(chosen).queryByText("Cantrips")).not.toBeInTheDocument();
    });

    // A1: a prepared spell is in `available` too, flagged prepared -- it must
    // show once, on the right, not also on the left.
    it("shows a prepared spell only on the right, never also on the left", () => {
      const held = preparedPair(makeSpellbookEntry({ spell: makeSpell({ id: 4, name: "Mage Armor", level: 1 }) }));
      const spellbook = makeSpellbook({ available: [held.available], prepared: [held.prepared] });

      renderView({ spellbook });

      expect(screen.getAllByText("Mage Armor")).toHaveLength(1);
      expect(within(screen.getByTestId("selection-chosen")).getByText("Mage Armor")).toBeInTheDocument();
    });

    it("shows only the selected class's spells in both columns", () => {
      const wizardSpell = makeSpellbookEntry({ spell: makeSpell({ id: 1, name: "Shield", level: 1 }), classId: 1 });
      const sorcererSpell = makeSpellbookEntry({
        spell: makeSpell({ id: 2, name: "Chaos Bolt", level: 1 }),
        classId: 2,
        className: "Sorcerer",
      });
      const wizardHeld = preparedPair(
        makeSpellbookEntry({ spell: makeSpell({ id: 3, name: "Mage Armor", level: 1 }), classId: 1 }),
      );
      const sorcererHeld = preparedPair(
        makeSpellbookEntry({
          spell: makeSpell({ id: 4, name: "Burning Hands", level: 1 }),
          classId: 2,
          className: "Sorcerer",
        }),
      );
      const spellbook = makeSpellbook({
        classes: [wizard, sorcerer],
        available: [wizardSpell, sorcererSpell, wizardHeld.available, sorcererHeld.available],
        prepared: [wizardHeld.prepared, sorcererHeld.prepared],
      });

      renderView({ spellbook, selectedClassId: 1 });

      expect(screen.getByText("Shield")).toBeInTheDocument();
      expect(screen.getByText("Mage Armor")).toBeInTheDocument();
      expect(screen.queryByText("Chaos Bolt")).not.toBeInTheDocument();
      expect(screen.queryByText("Burning Hands")).not.toBeInTheDocument();
    });

    // A3: unlisted entries get their own heading, below the listed ones.
    it("renders unlisted entries under 'Not on any spell list' inside the left column", () => {
      const listed = makeSpellbookEntry({ spell: makeSpell({ id: 1, name: "Shield", level: 1 }) });
      const unlisted = makeSpellbookEntry({ spell: makeSpell({ id: 2, name: "Tasha's Laughter", level: 1 }), unlisted: true });
      const spellbook = makeSpellbook({ available: [listed, unlisted] });

      renderView({ spellbook });

      const section = screen.getByTestId("selection-unlisted");
      expect(within(section).getByRole("heading", { name: "Not on any spell list" })).toBeInTheDocument();
      expect(within(section).getByText("Tasha's Laughter")).toBeInTheDocument();
      expect(within(section).queryByText("Shield")).not.toBeInTheDocument();
      expect(within(screen.getByTestId("selection-available")).getByText("Tasha's Laughter")).toBeInTheDocument();
    });

    // D2: an unprepared unlisted entry is re-preparable from here.
    it("lets an unlisted entry be prepared", () => {
      const unlisted = makeSpellbookEntry({ spell: makeSpell({ id: 2, name: "Tasha's Laughter", level: 1 }), unlisted: true });
      const spellbook = makeSpellbook({ available: [unlisted] });

      const { onPrepare } = renderView({ spellbook });
      fireEvent.click(within(rowFor(screen.getByTestId("selection-unlisted"), "Tasha's Laughter")).getByTestId("spell-action"));

      expect(onPrepare).toHaveBeenCalledWith(2, 1);
    });

    it("renders no unlisted or not-linked section when those groups are empty, but keeps both column headings", () => {
      renderView({ spellbook: makeSpellbook() });

      expect(screen.queryByTestId("selection-unlisted")).not.toBeInTheDocument();
      expect(screen.queryByText("Not on any spell list")).not.toBeInTheDocument();
      expect(screen.queryByTestId("selection-other")).not.toBeInTheDocument();
      expect(screen.queryByText("Not linked to a class")).not.toBeInTheDocument();
      expect(screen.getByRole("heading", { name: "Available" })).toBeInTheDocument();
      expect(screen.getByRole("heading", { name: "Prepared" })).toBeInTheDocument();
      expect(screen.queryByText(/No spells/i)).not.toBeInTheDocument();
    });
  });

  // A4 / R1 / R2 / R6
  describe("the 'Not linked to a class' group", () => {
    const legacyPrepared = makeSpellbookEntry({
      spell: makeSpell({ id: 10, name: "Mage Hand", level: 0 }),
      classId: null,
      className: null,
      prepared: true,
    });
    const foreignUnprepared = makeSpellbookEntry({
      spell: makeSpell({ id: 11, name: "Hunter's Mark", level: 1 }),
      classId: 77,
      className: "Fighter",
      prepared: false,
      unlisted: true,
    });

    it("is shown regardless of the selected class", () => {
      const spellbook = makeSpellbook({
        classes: [wizard, sorcerer],
        available: [legacyPrepared, foreignUnprepared],
        prepared: [legacyPrepared],
      });

      const { rerender, ...handlers } = renderView({ spellbook, selectedClassId: 1 });
      expect(within(screen.getByTestId("selection-other")).getByText("Mage Hand")).toBeInTheDocument();

      rerender(
        <SpellSelectionView
          spellbook={spellbook}
          filters={EMPTY_SPELL_FILTERS}
          selectedClassId={2}
          expandedIds={new Set()}
          pendingSpellId={null}
          onSelectClass={handlers.onSelectClass}
          onToggleExpand={handlers.onToggleExpand}
          onPrepare={handlers.onPrepare}
          onUnprepare={handlers.onUnprepare}
        />,
      );
      const other = screen.getByTestId("selection-other");
      expect(within(other).getByRole("heading", { name: "Not linked to a class" })).toBeInTheDocument();
      expect(within(other).getByText("Mage Hand")).toBeInTheDocument();
      expect(within(other).getByText("Hunter's Mark")).toBeInTheDocument();
    });

    it("renders each entry exactly once, including one that sits in both available and prepared", () => {
      const spellbook = makeSpellbook({ available: [legacyPrepared], prepared: [legacyPrepared] });

      renderView({ spellbook });

      expect(screen.getAllByText("Mage Hand")).toHaveLength(1);
    });

    // R2: unprepare passes the entry's own classId, even null (A2).
    it("unprepares a legacy row with classId null", () => {
      const spellbook = makeSpellbook({ available: [legacyPrepared], prepared: [legacyPrepared] });

      const { onUnprepare } = renderView({ spellbook });
      fireEvent.click(within(rowFor(screen.getByTestId("selection-other"), "Mage Hand")).getByTestId("spell-action"));

      expect(onUnprepare).toHaveBeenCalledWith(10, null);
    });

    it("disables preparing an unlinked entry with an explanation, and never calls onPrepare", () => {
      const spellbook = makeSpellbook({ available: [foreignUnprepared] });

      const { onPrepare } = renderView({ spellbook });
      const button = within(rowFor(screen.getByTestId("selection-other"), "Hunter's Mark")).getByTestId("spell-action");

      expect(button).toHaveAttribute("aria-disabled", "true");
      expect(button).toHaveAccessibleDescription(/isn't linked to one of your classes/);
      fireEvent.click(button);
      expect(onPrepare).not.toHaveBeenCalled();
    });

    // R6 / A9
    it("marks its rows 'Not linked to a class', and leaves linked rows unmarked", () => {
      const linked = makeSpellbookEntry({ spell: makeSpell({ id: 1, name: "Shield", level: 1 }) });
      const spellbook = makeSpellbook({ available: [linked, legacyPrepared], prepared: [legacyPrepared] });

      renderView({ spellbook });

      expect(within(rowFor(document.body, "Mage Hand")).getByTestId("spell-unlinked")).toHaveTextContent(
        "Not linked to a class",
      );
      expect(within(rowFor(document.body, "Shield")).queryByTestId("spell-unlinked")).not.toBeInTheDocument();
    });
  });

  describe("class switch (R7)", () => {
    it("renders a combobox for a multiclass character and reports a change", () => {
      const spellbook = makeSpellbook({ classes: [wizard, sorcerer] });

      const { onSelectClass } = renderView({ spellbook, selectedClassId: 1 });
      const select = screen.getByRole("combobox");
      expect(select).toHaveValue("1");

      fireEvent.change(select, { target: { value: "2" } });
      expect(onSelectClass).toHaveBeenCalledWith(2);
    });

    it("swaps both lists and both counters when the selected class changes", () => {
      const wizardSpell = makeSpellbookEntry({ spell: makeSpell({ id: 1, name: "Shield", level: 1 }), classId: 1 });
      const sorcererSpell = makeSpellbookEntry({
        spell: makeSpell({ id: 2, name: "Chaos Bolt", level: 1 }),
        classId: 2,
        className: "Sorcerer",
      });
      const sorcererHeld = preparedPair(
        makeSpellbookEntry({
          spell: makeSpell({ id: 3, name: "Burning Hands", level: 1 }),
          classId: 2,
          className: "Sorcerer",
        }),
      );
      const spellbook = makeSpellbook({
        classes: [
          { ...wizard, preparedCantrips: 1, preparedSpells: 2 },
          { ...sorcerer, preparedCantrips: 3, preparedSpells: 1 },
        ],
        available: [wizardSpell, sorcererSpell, sorcererHeld.available],
        prepared: [sorcererHeld.prepared],
      });

      const { rerender, ...handlers } = renderView({ spellbook, selectedClassId: 1 });
      expect(screen.getByText("Shield")).toBeInTheDocument();
      expect(screen.getByTestId("counter-cantrips")).toHaveTextContent("1 / 4");
      expect(screen.getByTestId("counter-spells")).toHaveTextContent("2 / 9");

      rerender(
        <SpellSelectionView
          spellbook={spellbook}
          filters={EMPTY_SPELL_FILTERS}
          selectedClassId={2}
          expandedIds={new Set()}
          pendingSpellId={null}
          onSelectClass={handlers.onSelectClass}
          onToggleExpand={handlers.onToggleExpand}
          onPrepare={handlers.onPrepare}
          onUnprepare={handlers.onUnprepare}
        />,
      );
      expect(screen.queryByText("Shield")).not.toBeInTheDocument();
      expect(within(screen.getByTestId("selection-available")).getByText("Chaos Bolt")).toBeInTheDocument();
      expect(within(screen.getByTestId("selection-chosen")).getByText("Burning Hands")).toBeInTheDocument();
      expect(screen.getByTestId("counter-cantrips")).toHaveTextContent("3 / 4");
      expect(screen.getByTestId("counter-spells")).toHaveTextContent("1 / 6");
    });

    it("renders a single-class character's class as static text, not a control", () => {
      renderView({ spellbook: makeSpellbook({ classes: [wizard] }) });

      expect(screen.queryByRole("combobox")).not.toBeInTheDocument();
      expect(screen.getByTestId("selection-class")).toHaveTextContent("Wizard");
    });
  });

  describe("counters (R3) and wording (R4)", () => {
    // A8: the counts are the server's, not the rendered rows -- here the
    // class claims 3 cantrips while only one cantrip row is on screen.
    it("reads the server's per-class counts under a 'Prepared' caption for a Wizard", () => {
      const held = preparedPair(makeSpellbookEntry({ spell: makeSpell({ id: 1, name: "Light", level: 0 }) }));
      const spellbook = makeSpellbook({
        classes: [{ ...wizard, preparedCantrips: 3, preparedSpells: 6 }],
        available: [held.available],
        prepared: [held.prepared],
      });

      renderView({ spellbook });

      const counters = screen.getByTestId("budget-counters");
      expect(within(counters).getByText("Prepared")).toBeInTheDocument();
      expect(screen.getByTestId("counter-cantrips")).toHaveTextContent("Cantrips");
      expect(screen.getByTestId("counter-cantrips")).toHaveTextContent("3 / 4");
      expect(screen.getByTestId("counter-spells")).toHaveTextContent("Spells");
      expect(screen.getByTestId("counter-spells")).toHaveTextContent("6 / 9");
      expect(screen.getByRole("heading", { name: "Prepared" })).toBeInTheDocument();
      expect(within(rowFor(document.body, "Light")).getByTestId("spell-action")).toHaveAccessibleName(
        "Unprepare Light",
      );
    });

    // R4: a Sorcerer never sees "prepared" anywhere in the pane -- counters,
    // the right column's heading, row reasons -- nor hears it in an arrow's
    // name. The unlinked row is here to catch the disabledReason's wording.
    it("never shows or announces 'prepared' to a Sorcerer", () => {
      const available = makeSpellbookEntry({
        spell: makeSpell({ id: 1, name: "Chaos Bolt", level: 1 }),
        classId: 2,
        className: "Sorcerer",
      });
      const held = preparedPair(
        makeSpellbookEntry({
          spell: makeSpell({ id: 2, name: "Burning Hands", level: 1 }),
          classId: 2,
          className: "Sorcerer",
        }),
      );
      const unlinkedUnprepared = makeSpellbookEntry({
        spell: makeSpell({ id: 3, name: "Hunter's Mark", level: 1 }),
        classId: null,
        className: null,
        prepared: false,
        unlisted: true,
      });
      const spellbook = makeSpellbook({
        classes: [{ ...sorcerer, preparedCantrips: 2, preparedSpells: 1 }],
        available: [available, held.available, unlinkedUnprepared],
        prepared: [held.prepared],
      });

      renderView({ spellbook, selectedClassId: 2 });

      expect(screen.queryByText(/prepared/i)).not.toBeInTheDocument();
      expect(within(screen.getByTestId("budget-counters")).getByText("Known")).toBeInTheDocument();
      expect(screen.getByRole("heading", { name: "Known" })).toBeInTheDocument();
      for (const button of screen.getAllByTestId("spell-action")) {
        expect(button).not.toHaveAccessibleName(/prepare/i);
      }
      expect(within(rowFor(document.body, "Chaos Bolt")).getByTestId("spell-action")).toHaveAccessibleName(
        "Learn Chaos Bolt",
      );
      expect(within(rowFor(document.body, "Burning Hands")).getByTestId("spell-action")).toHaveAccessibleName(
        "Forget Burning Hands",
      );
    });

    it("reads '— / —' for both counters, and uses a neutral heading, when the budget is null", () => {
      const spellbook = makeSpellbook({
        classes: [makeClass({ className: "Homebrew", budget: null, preparedCantrips: 2, preparedSpells: 3 })],
      });

      renderView({ spellbook });

      expect(screen.getByTestId("counter-cantrips")).toHaveTextContent("— / —");
      expect(screen.getByTestId("counter-spells")).toHaveTextContent("— / —");
      expect(screen.getByRole("heading", { name: "Chosen spells" })).toBeInTheDocument();
      expect(screen.queryByText("Prepared")).not.toBeInTheDocument();
      expect(screen.queryByText("Known")).not.toBeInTheDocument();
    });

    it("warns when over budget but still lets the action through", () => {
      const shield = makeSpellbookEntry({ spell: makeSpell({ id: 1, name: "Shield", level: 1 }) });
      const spellbook = makeSpellbook({
        classes: [{ ...wizard, preparedCantrips: 1, preparedSpells: 10 }],
        available: [shield],
      });

      const { onPrepare } = renderView({ spellbook });

      expect(screen.getByTestId("counter-spells")).toHaveClass("text-amber-400");
      expect(screen.getByTestId("counter-cantrips")).not.toHaveClass("text-amber-400");
      fireEvent.click(within(rowFor(document.body, "Shield")).getByTestId("spell-action"));
      expect(onPrepare).toHaveBeenCalledWith(1, 1);
    });

    // Review F2 (WCAG 1.4.1): colour alone is no signal to a colour-blind
    // player or a screen reader -- over budget also says so in visible text.
    it("says 'Over budget' in text on an over-budget counter only, and the action still fires", () => {
      const shield = makeSpellbookEntry({ spell: makeSpell({ id: 1, name: "Shield", level: 1 }) });
      const spellbook = makeSpellbook({
        // Spells over (10 / 9), cantrips exactly at the max (4 / 4).
        classes: [{ ...wizard, preparedCantrips: 4, preparedSpells: 10 }],
        available: [shield],
      });

      const { onPrepare } = renderView({ spellbook });

      expect(screen.getByTestId("counter-spells")).toHaveTextContent("Over budget");
      expect(screen.getByTestId("counter-cantrips")).not.toHaveTextContent("Over budget");
      expect(screen.getAllByText("Over budget")).toHaveLength(1);
      fireEvent.click(within(rowFor(document.body, "Shield")).getByTestId("spell-action"));
      expect(onPrepare).toHaveBeenCalledWith(1, 1);
    });

    it("shows no 'Over budget' text when under budget, and the action still fires", () => {
      const shield = makeSpellbookEntry({ spell: makeSpell({ id: 1, name: "Shield", level: 1 }) });
      const spellbook = makeSpellbook({
        classes: [{ ...wizard, preparedCantrips: 1, preparedSpells: 2 }],
        available: [shield],
      });

      const { onPrepare } = renderView({ spellbook });

      expect(screen.queryByText("Over budget")).not.toBeInTheDocument();
      fireEvent.click(within(rowFor(document.body, "Shield")).getByTestId("spell-action"));
      expect(onPrepare).toHaveBeenCalledWith(1, 1);
    });
  });

  describe("arrows (R2)", () => {
    it("calls onPrepare(spellId, classId) from the left and onUnprepare(spellId, classId) from the right", () => {
      const shield = makeSpellbookEntry({ spell: makeSpell({ id: 5, name: "Shield", level: 1 }) });
      const held = preparedPair(makeSpellbookEntry({ spell: makeSpell({ id: 6, name: "Mage Armor", level: 1 }) }));
      const spellbook = makeSpellbook({ available: [shield, held.available], prepared: [held.prepared] });

      const { onPrepare, onUnprepare } = renderView({ spellbook });

      fireEvent.click(within(rowFor(screen.getByTestId("selection-available"), "Shield")).getByTestId("spell-action"));
      expect(onPrepare).toHaveBeenCalledWith(5, 1);

      fireEvent.click(within(rowFor(screen.getByTestId("selection-chosen"), "Mage Armor")).getByTestId("spell-action"));
      expect(onUnprepare).toHaveBeenCalledWith(6, 1);
    });

    // pendingSpellId is spell-level: both class-rows of the same spell are
    // pending, which is correct given the hook's single in-flight gate.
    it("disables every row whose spell is the pending one, and only those", () => {
      const wizardShield = makeSpellbookEntry({ spell: makeSpell({ id: 5, name: "Shield", level: 1 }), classId: 1 });
      const sorcererShield = preparedPair(
        makeSpellbookEntry({
          spell: makeSpell({ id: 5, name: "Shield", level: 1 }),
          classId: 2,
          className: "Sorcerer",
        }),
      );
      const other = preparedPair(
        makeSpellbookEntry({ spell: makeSpell({ id: 6, name: "Mage Armor", level: 1 }), classId: 1 }),
      );
      const legacyShield = makeSpellbookEntry({
        spell: makeSpell({ id: 5, name: "Shield", level: 1 }),
        classId: null,
        className: null,
        prepared: true,
      });
      const spellbook = makeSpellbook({
        classes: [wizard, sorcerer],
        available: [wizardShield, sorcererShield.available, other.available, legacyShield],
        prepared: [sorcererShield.prepared, other.prepared, legacyShield],
      });

      renderView({ spellbook, selectedClassId: 1, pendingSpellId: 5 });

      expect(within(rowFor(screen.getByTestId("selection-available"), "Shield")).getByTestId("spell-action")).toBeDisabled();
      expect(within(rowFor(screen.getByTestId("selection-other"), "Shield")).getByTestId("spell-action")).toBeDisabled();
      expect(within(rowFor(document.body, "Mage Armor")).getByTestId("spell-action")).toBeEnabled();
    });

    it("renders no Cast or Use buttons, even on an expanded row", () => {
      const shield = makeSpellbookEntry({ spell: makeSpell({ id: 5, name: "Shield", level: 1 }) });
      const spellbook = makeSpellbook({ available: [shield] });

      renderView({ spellbook, expandedIds: new Set(["5:1"]) });

      expect(screen.getByText(shield.spell.description)).toBeInTheDocument();
      expect(screen.queryByTestId("spell-cast")).not.toBeInTheDocument();
      expect(screen.queryByTestId("spell-use")).not.toBeInTheDocument();
    });
  });

  // R5
  describe("duplicate-class confirmation", () => {
    function duplicateSetup() {
      const wizardShield = makeSpellbookEntry({ spell: makeSpell({ id: 5, name: "Shield", level: 1 }), classId: 1 });
      const sorcererShield = preparedPair(
        makeSpellbookEntry({
          spell: makeSpell({ id: 5, name: "Shield", level: 1 }),
          classId: 2,
          className: "Sorcerer",
        }),
      );
      return makeSpellbook({
        classes: [wizard, sorcerer],
        available: [wizardShield, sorcererShield.available],
        prepared: [sorcererShield.prepared],
      });
    }

    it("asks first, naming the other class, and prepares on confirm", () => {
      const confirm = vi.spyOn(window, "confirm").mockReturnValue(true);

      const { onPrepare } = renderView({ spellbook: duplicateSetup(), selectedClassId: 1 });
      fireEvent.click(within(rowFor(screen.getByTestId("selection-available"), "Shield")).getByTestId("spell-action"));

      expect(confirm).toHaveBeenCalledTimes(1);
      expect(confirm.mock.calls[0][0]).toMatch(/Sorcerer/);
      expect(confirm.mock.calls[0][0]).toMatch(/second slot/);
      expect(onPrepare).toHaveBeenCalledWith(5, 1);
    });

    // Review F1: window.confirm's text isn't in the DOM, so the pane-wide
    // queryByText sweep can't see it -- capture the message instead.
    it("never says 'prepared' in the confirmation to a Sorcerer holding the spell through a Wizard", () => {
      const confirm = vi.spyOn(window, "confirm").mockReturnValue(true);
      const sorcererShield = makeSpellbookEntry({
        spell: makeSpell({ id: 5, name: "Shield", level: 1 }),
        classId: 2,
        className: "Sorcerer",
      });
      const wizardShield = preparedPair(
        makeSpellbookEntry({ spell: makeSpell({ id: 5, name: "Shield", level: 1 }), classId: 1 }),
      );
      const spellbook = makeSpellbook({
        classes: [wizard, sorcerer],
        available: [sorcererShield, wizardShield.available],
        prepared: [wizardShield.prepared],
      });

      const { onPrepare } = renderView({ spellbook, selectedClassId: 2 });
      fireEvent.click(within(rowFor(screen.getByTestId("selection-available"), "Shield")).getByTestId("spell-action"));

      expect(confirm).toHaveBeenCalledTimes(1);
      expect(confirm.mock.calls[0][0]).toMatch(/Wizard/);
      expect(confirm.mock.calls[0][0]).not.toMatch(/prepared/i);
      expect(onPrepare).toHaveBeenCalledWith(5, 2);
    });

    it("never says 'prepared' in the confirmation to a Sorcerer when the other holding is class-less", () => {
      const confirm = vi.spyOn(window, "confirm").mockReturnValue(true);
      const sorcererShield = makeSpellbookEntry({
        spell: makeSpell({ id: 5, name: "Shield", level: 1 }),
        classId: 2,
        className: "Sorcerer",
      });
      const legacyShield = makeSpellbookEntry({
        spell: makeSpell({ id: 5, name: "Shield", level: 1 }),
        classId: null,
        className: null,
        prepared: true,
      });
      const spellbook = makeSpellbook({
        classes: [sorcerer],
        available: [sorcererShield, legacyShield],
        prepared: [legacyShield],
      });

      renderView({ spellbook, selectedClassId: 2 });
      fireEvent.click(within(rowFor(screen.getByTestId("selection-available"), "Shield")).getByTestId("spell-action"));

      expect(confirm).toHaveBeenCalledTimes(1);
      expect(confirm.mock.calls[0][0]).toMatch(/without a class link/);
      expect(confirm.mock.calls[0][0]).not.toMatch(/prepared|null/i);
    });

    it("does nothing on cancel", () => {
      vi.spyOn(window, "confirm").mockReturnValue(false);

      const { onPrepare } = renderView({ spellbook: duplicateSetup(), selectedClassId: 1 });
      fireEvent.click(within(rowFor(screen.getByTestId("selection-available"), "Shield")).getByTestId("spell-action"));

      expect(onPrepare).not.toHaveBeenCalled();
    });

    it("shows no confirmation for a spell not held through another class", () => {
      const confirm = vi.spyOn(window, "confirm").mockReturnValue(true);
      const shield = makeSpellbookEntry({ spell: makeSpell({ id: 5, name: "Shield", level: 1 }) });

      const { onPrepare } = renderView({ spellbook: makeSpellbook({ available: [shield] }) });
      fireEvent.click(within(rowFor(document.body, "Shield")).getByTestId("spell-action"));

      expect(confirm).not.toHaveBeenCalled();
      expect(onPrepare).toHaveBeenCalledWith(5, 1);
    });
  });

  describe("filters and expansion", () => {
    it("applies the one filter state to every group", () => {
      const shield = makeSpellbookEntry({ spell: makeSpell({ id: 1, name: "Shield", level: 1 }) });
      const sleep = makeSpellbookEntry({ spell: makeSpell({ id: 2, name: "Sleep", level: 1 }) });
      const heldShieldOfFaith = preparedPair(
        makeSpellbookEntry({ spell: makeSpell({ id: 3, name: "Shield of Faith", level: 1 }) }),
      );
      const heldMageArmor = preparedPair(makeSpellbookEntry({ spell: makeSpell({ id: 4, name: "Mage Armor", level: 1 }) }));
      const unlistedShieldBash = makeSpellbookEntry({
        spell: makeSpell({ id: 5, name: "Shield Bash", level: 1 }),
        unlisted: true,
      });
      const legacyShieldWall = makeSpellbookEntry({
        spell: makeSpell({ id: 6, name: "Shield Wall", level: 1 }),
        classId: null,
        className: null,
        prepared: true,
      });
      const legacyHaste = makeSpellbookEntry({
        spell: makeSpell({ id: 7, name: "Haste", level: 3 }),
        classId: null,
        className: null,
        prepared: true,
      });
      const spellbook = makeSpellbook({
        available: [shield, sleep, heldShieldOfFaith.available, heldMageArmor.available, unlistedShieldBash],
        prepared: [heldShieldOfFaith.prepared, heldMageArmor.prepared, legacyShieldWall, legacyHaste],
      });

      renderView({ spellbook, filters: { ...EMPTY_SPELL_FILTERS, name: "shield" } });

      expect(screen.getByText("Shield")).toBeInTheDocument();
      expect(screen.getByText("Shield of Faith")).toBeInTheDocument();
      expect(screen.getByText("Shield Bash")).toBeInTheDocument();
      expect(screen.getByText("Shield Wall")).toBeInTheDocument();
      expect(screen.queryByText("Sleep")).not.toBeInTheDocument();
      expect(screen.queryByText("Mage Armor")).not.toBeInTheDocument();
      expect(screen.queryByText("Haste")).not.toBeInTheDocument();
    });

    it("hides a sub-section whose entries are all filtered out", () => {
      const unlisted = makeSpellbookEntry({ spell: makeSpell({ id: 5, name: "Shield Bash", level: 1 }), unlisted: true });
      const spellbook = makeSpellbook({ available: [unlisted] });

      renderView({ spellbook, filters: { ...EMPTY_SPELL_FILTERS, name: "fire" } });

      expect(screen.queryByTestId("selection-unlisted")).not.toBeInTheDocument();
    });

    it("toggles expansion by (spell.id, classId) and shows the description when expanded", () => {
      const shield = makeSpellbookEntry({ spell: makeSpell({ id: 5, name: "Shield", level: 1 }), classId: 1 });
      const spellbook = makeSpellbook({ available: [shield] });

      const { onToggleExpand } = renderView({ spellbook });
      expect(screen.queryByText(shield.spell.description)).not.toBeInTheDocument();

      fireEvent.click(screen.getByText("Shield"));
      expect(onToggleExpand).toHaveBeenCalledWith("5:1");
    });
  });

  // --- E2 sheet-parity Task 9: granted spells, badges and use counters -----------

  describe("granted spells (Task 9)", () => {
    it("lists every granted row in a Granted section, with its source name", () => {
      const granted = [
        makeGrantedSpell({ spellEffectId: 1, spellName: "Misty Step", sourceName: "Fey Ancestry", featureName: "Fey Step" }),
        makeGrantedSpell({ spellEffectId: 2, spellName: "Darkness", sourceName: "Drow Magic", featureName: null, accessType: "PERMANENT", maxUses: null, regainAt: null, used: null }),
      ];
      const spellbook = makeSpellbook({ granted });

      renderView({ spellbook });

      const section = screen.getByTestId("selection-granted");
      expect(within(section).getByRole("heading", { name: "Granted" })).toBeInTheDocument();
      expect(within(section).getByText("Misty Step")).toBeInTheDocument();
      expect(within(section).getByText("Fey Ancestry · Fey Step")).toBeInTheDocument();
      expect(within(section).getByText("Darkness")).toBeInTheDocument();
      expect(within(section).getByText("Drow Magic")).toBeInTheDocument();
    });

    it("renders no Granted section when there are no granted rows", () => {
      renderView({ spellbook: makeSpellbook() });
      expect(screen.queryByTestId("selection-granted")).not.toBeInTheDocument();
    });

    it("renders no Granted section when `granted` is entirely absent from the payload", () => {
      const spellbook = makeSpellbook();
      delete (spellbook as Partial<Spellbook>).granted;
      renderView({ spellbook });
      expect(screen.queryByTestId("selection-granted")).not.toBeInTheDocument();
    });

    it("shows ALWAYS_PREPARED grants in the Chosen column, badged, alongside the ordinary prepared list", () => {
      const shield = makeSpellbookEntry({ spell: makeSpell({ id: 5, name: "Shield", level: 1 }) });
      const alwaysPrepared = makeGrantedSpell({
        spellEffectId: 9,
        spellName: "Thaumaturgy",
        accessType: "ALWAYS_PREPARED",
        maxUses: null,
        regainAt: null,
        used: null,
      });
      const spellbook = makeSpellbook({ available: [shield], prepared: [], granted: [alwaysPrepared] });

      renderView({ spellbook });

      const chosen = screen.getByTestId("selection-chosen");
      expect(within(chosen).getByText("Thaumaturgy")).toBeInTheDocument();
      expect(within(within(chosen).getByTestId("granted-row")).getByTestId("granted-badge")).toHaveTextContent(
        "Always prepared",
      );
    });

    it("never counts an ALWAYS_PREPARED grant toward the prepared-count-vs-budget display", () => {
      const alwaysPrepared = makeGrantedSpell({
        spellEffectId: 9,
        accessType: "ALWAYS_PREPARED",
        maxUses: null,
        regainAt: null,
        used: null,
      });
      const spellbook = makeSpellbook({
        classes: [{ ...wizard, preparedCantrips: 1, preparedSpells: 2 }],
        granted: [alwaysPrepared],
      });

      renderView({ spellbook });

      // The counter reads the server's own count (1/4, 2/9) -- the granted
      // row rendered above is not folded into it.
      expect(screen.getByTestId("counter-cantrips")).toHaveTextContent("1 / 4");
      expect(screen.getByTestId("counter-spells")).toHaveTextContent("2 / 9");
    });

    it("badges an Available entry whose spell is also granted via EXPANDED_LIST", () => {
      const shield = makeSpellbookEntry({ spell: makeSpell({ id: 5, name: "Shield", level: 1 }) });
      const expandedGrant = makeGrantedSpell({
        spellEffectId: 9,
        spellId: 5,
        accessType: "EXPANDED_LIST",
        maxUses: null,
        regainAt: null,
        used: null,
      });
      const spellbook = makeSpellbook({ available: [shield], granted: [expandedGrant] });

      renderView({ spellbook });

      const row = rowFor(screen.getByTestId("selection-available"), "Shield");
      expect(within(row).getByTestId("spell-badge")).toHaveTextContent("Expanded list");
    });

    it("does not badge an Available entry whose spell isn't granted", () => {
      const shield = makeSpellbookEntry({ spell: makeSpell({ id: 5, name: "Shield", level: 1 }) });
      renderView({ spellbook: makeSpellbook({ available: [shield] }) });

      const row = rowFor(screen.getByTestId("selection-available"), "Shield");
      expect(within(row).queryByTestId("spell-badge")).not.toBeInTheDocument();
    });

    it("shows hexagons and a Use button for a LIMITED granted row, wired through the counters prop", () => {
      const limited = makeGrantedSpell({ spellEffectId: 9, accessType: "LIMITED", maxUses: 2, used: 1 });
      const spend = vi.fn();
      const counters = fakeCounters({
        usedFor: (key) => (key === spellEffectCounterKey(9, null) ? 1 : undefined),
        spend,
      });
      const spellbook = makeSpellbook({ granted: [limited] });

      renderView({ spellbook, counters });

      const row = within(screen.getByTestId("selection-granted")).getByTestId("granted-row");
      expect(within(row).getAllByTestId("use-hexagon")).toHaveLength(2);

      fireEvent.click(within(row).getByTestId("granted-use"));
      expect(spend).toHaveBeenCalledWith(spellEffectCounterKey(9, null), limited.useCost);
    });

    // F3: without a counters prop at all (or once seeded, if this key just
    // isn't in it yet), the row must show the WIRE `used` value, not a
    // hardcoded 0 -- rendering "unspent" for a row the server says already
    // has uses spent would be a visible regression on its own.
    it("falls back to the granted row's own `used` when no counters prop is given", () => {
      const limited = makeGrantedSpell({ spellEffectId: 9, accessType: "LIMITED", maxUses: 2, used: 1 });
      const spellbook = makeSpellbook({ granted: [limited] });

      renderView({ spellbook });

      const row = within(screen.getByTestId("selection-granted")).getByTestId("granted-row");
      const hexagons = within(row).getAllByTestId("use-hexagon");
      expect(hexagons).toHaveLength(2);
      // maxUses: 2, used: 1 -> exactly one hexagon drawn full (its fraction>0
      // clip-fill polygon), one drawn as outline only. The pre-fix fallback
      // (a hardcoded 0) would show BOTH as full -- `used` never taken from
      // the wire at all.
      const filled = hexagons.filter((hex) => hex.querySelectorAll("polygon").length > 1);
      expect(filled).toHaveLength(1);
    });

    it("never shows a Use button for a non-LIMITED granted row", () => {
      const permanent = makeGrantedSpell({
        spellEffectId: 9,
        accessType: "PERMANENT",
        maxUses: null,
        regainAt: null,
        used: null,
      });
      const spellbook = makeSpellbook({ granted: [permanent] });

      renderView({ spellbook, counters: fakeCounters() });

      const row = within(screen.getByTestId("selection-granted")).getByTestId("granted-row");
      expect(within(row).queryByTestId("granted-use")).not.toBeInTheDocument();
      expect(within(row).queryByTestId("use-hexagons")).not.toBeInTheDocument();
    });

    it("disables the Use button while busy, mirroring AbilityRow's own use-counter", () => {
      const limited = makeGrantedSpell({ spellEffectId: 9, accessType: "LIMITED", maxUses: 2, used: 0 });
      const spellbook = makeSpellbook({ granted: [limited] });

      renderView({ spellbook, counters: fakeCounters({ busy: true }) });

      const row = within(screen.getByTestId("selection-granted")).getByTestId("granted-row");
      expect(within(row).getByTestId("granted-use")).toBeDisabled();
    });
  });

  // --- B3a Task 10: picked spells under Granted ----------------------------------
  describe("picked spells (B3a Task 10)", () => {
    const pick = (overrides: Partial<Parameters<typeof makeGrantedSpell>[0]> = {}) =>
      makeGrantedSpell({
        spellEffectId: null,
        characterPickId: 7,
        spellName: "Fire Bolt",
        spellLevel: 0,
        accessType: "PERMANENT",
        maxUses: null,
        regainAt: null,
        used: null,
        featureName: "Spellcasting",
        sourceName: "Wizard",
        ...overrides,
      });

    it("pickedSpellIsListedWithItsSource", () => {
      renderView({ spellbook: makeSpellbook({ granted: [pick()] }) });

      const row = within(screen.getByTestId("selection-granted")).getByTestId("granted-row");
      expect(row).toHaveTextContent("Fire Bolt");
      expect(within(row).getByTestId("granted-source")).toHaveTextContent("Wizard · Spellcasting");
      expect(within(row).queryByTestId("granted-use")).not.toBeInTheDocument();
    });

    it("limitedPickedSpellHasACounter", () => {
      const spend = vi.fn();
      const classPick = pick({ accessType: "LIMITED", maxUses: 2, used: 1, regainAt: "LONG_REST" });
      const featPick = pick({
        spellEffectId: null,
        characterPickId: null,
        characterFeatPickId: 3,
        characterFeatId: 9,
        spellName: "Shield",
        accessType: "LIMITED",
        maxUses: 1,
        used: 0,
        regainAt: "LONG_REST",
      });
      renderView({
        spellbook: makeSpellbook({ granted: [classPick, featPick] }),
        counters: fakeCounters({ usedFor: (key) => (key === grantedCounterKey(classPick) ? 1 : undefined), spend }),
      });

      const rows = within(screen.getByTestId("selection-granted")).getAllByTestId("granted-row");
      expect(within(rows[0]).getAllByTestId("use-hexagon")).toHaveLength(2);
      fireEvent.click(within(rows[0]).getByTestId("granted-use"));
      expect(spend).toHaveBeenLastCalledWith(grantedCounterKey(classPick), 1);
      fireEvent.click(within(rows[1]).getByTestId("granted-use"));
      expect(spend).toHaveBeenLastCalledWith(grantedCounterKey(featPick), 1);
      expect(grantedCounterKey(featPick)).not.toBe(grantedCounterKey(classPick));
    });

    it("atWillBadge", () => {
      renderView({ spellbook: makeSpellbook({ granted: [pick({ atWill: true })] }) });

      const row = within(screen.getByTestId("selection-granted")).getByTestId("granted-row");
      expect(within(row).getByTestId("granted-badge")).toHaveTextContent("At will");
    });

    it("castingNumbersAreShown", () => {
      renderView({
        spellbook: makeSpellbook({ granted: [pick({ ability: "INT", saveDc: 14, attackBonus: 6 })] }),
      });

      const row = within(screen.getByTestId("selection-granted")).getByTestId("granted-row");
      expect(within(row).getByTestId("granted-casting")).toHaveTextContent("INT · DC 14 · +6 to hit");
    });

    it("keeps a negative attack bonus signed", () => {
      renderView({ spellbook: makeSpellbook({ granted: [pick({ ability: "CHA", saveDc: 7, attackBonus: -1 })] }) });
      expect(screen.getByTestId("granted-casting")).toHaveTextContent("CHA · DC 7 · -1 to hit");
    });

    it("rowsWithoutNumbersShowNone", () => {
      renderView({ spellbook: makeSpellbook({ granted: [pick()] }) });

      const row = within(screen.getByTestId("selection-granted")).getByTestId("granted-row");
      expect(within(row).queryByTestId("granted-casting")).not.toBeInTheDocument();
      expect(row.textContent).not.toMatch(/null|undefined|NaN/);
    });

    it("renders only the parts that are present", () => {
      const { unmount } = renderView({ spellbook: makeSpellbook({ granted: [pick({ ability: "WIS" })] }) });
      expect(screen.getByTestId("granted-casting")).toHaveTextContent(/^WIS$/);
      unmount();

      renderView({ spellbook: makeSpellbook({ granted: [pick({ saveDc: 13, attackBonus: 5 })] }) });
      expect(screen.getByTestId("granted-casting")).toHaveTextContent(/^DC 13 · \+5 to hit$/);
    });

    it("shows no negative remaining when used exceeds maxUses", () => {
      const over = pick({ accessType: "LIMITED", maxUses: 1, used: 3, regainAt: "LONG_REST" });
      renderView({
        spellbook: makeSpellbook({ granted: [over] }),
        counters: fakeCounters({ usedFor: () => 3 }),
      });

      const row = screen.getByTestId("granted-row");
      expect(within(row).getByTestId("granted-use")).toBeDisabled();
      expect(row.textContent).not.toMatch(/-\d/);
    });

    it("keysDoNotCollideAcrossOwners", () => {
      const effect = makeGrantedSpell({ spellEffectId: 5, spellName: "Misty Step", used: 0, maxUses: 1 });
      const classPick = pick({ characterPickId: 5, spellName: "Fire Bolt", accessType: "LIMITED", maxUses: 1, used: 0 });
      const spend = vi.fn();
      const usedByKey = new Map([
        [grantedCounterKey(effect), 0],
        [grantedCounterKey(classPick), 1],
      ]);
      renderView({
        spellbook: makeSpellbook({ granted: [effect, classPick] }),
        counters: fakeCounters({ usedFor: (key) => usedByKey.get(key), spend }),
      });

      const rows = within(screen.getByTestId("selection-granted")).getAllByTestId("granted-row");
      expect(rows).toHaveLength(2);
      // Separate counters: the effect shows 0 spent, the pick 1 spent.
      expect(within(rows[0]).getByTestId("granted-use")).not.toBeDisabled();
      expect(within(rows[1]).getByTestId("granted-use")).toBeDisabled();
      fireEvent.click(within(rows[0]).getByTestId("granted-use"));
      expect(spend).toHaveBeenCalledWith("spellEffect:5:", 1);
    });
  });
});
