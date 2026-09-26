import { describe, expect, it, vi } from "vitest";
import { fireEvent, render, screen, within } from "@testing-library/react";
import { makeGrantedSpell, makeSpell, makeSpellbookEntry } from "@/test/spellFixtures";
import { Spellbook, SpellbookClass } from "@/types/CharacterSheetTypes";
import { UseCounterActions } from "@/pages/CharacterSheet/BattleView/AbilityRow";
import { spellEffectCounterKey } from "@/hooks/useUseState";
import { EMPTY_SPELL_FILTERS } from "./spellsUtils";
import SpellView from "./SpellView";

// Mirrors spellsUtils.test.ts's local factories -- not shared via
// spellFixtures.ts because only makeSpell()/makeSpellbookEntry() are used
// across Tasks 3-6 (R6 in the Task 2 rulings); a whole Spellbook fixture is
// specific to the tests that need one.
function makeClass(overrides: Partial<SpellbookClass> = {}): SpellbookClass {
  return {
    classId: 1,
    className: "Wizard",
    spellcastingAbility: "INT",
    spellcasting: null,
    budget: null,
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

describe("SpellView", () => {
  it("renders one segment per level present, headed 'Cantrips', 'Level 1', 'Level 2'...", () => {
    const cantrip = makeSpellbookEntry({ spell: makeSpell({ id: 1, name: "Light", level: 0 }) });
    const lvl1 = makeSpellbookEntry({ spell: makeSpell({ id: 2, name: "Magic Missile", level: 1 }) });
    const lvl2 = makeSpellbookEntry({ spell: makeSpell({ id: 3, name: "Scorching Ray", level: 2 }) });
    const spellbook = makeSpellbook({ prepared: [cantrip, lvl1, lvl2] });

    render(
      <SpellView
        spellbook={spellbook}
        filters={EMPTY_SPELL_FILTERS}
        expandedIds={new Set()}
        onToggleExpand={vi.fn()}
      />,
    );

    expect(screen.getByText(/^Cantrips/)).toBeInTheDocument();
    expect(screen.getByText(/^Level 1/)).toBeInTheDocument();
    expect(screen.getByText(/^Level 2/)).toBeInTheDocument();
  });

  it("shows each levelled segment's slot count from slots.slotsByLevel", () => {
    const lvl1 = makeSpellbookEntry({ spell: makeSpell({ id: 1, name: "Magic Missile", level: 1 }) });
    const lvl3 = makeSpellbookEntry({ spell: makeSpell({ id: 2, name: "Fireball", level: 3 }) });
    const spellbook = makeSpellbook({
      slots: { slotsByLevel: [4, 3, 2, 0, 0, 0, 0, 0, 0], pactSlots: null, pactSlotLevel: null },
      prepared: [lvl1, lvl3],
    });

    render(
      <SpellView
        spellbook={spellbook}
        filters={EMPTY_SPELL_FILTERS}
        expandedIds={new Set()}
        onToggleExpand={vi.fn()}
      />,
    );

    expect(screen.getByText("Level 1 · 4 slots")).toBeInTheDocument();
    expect(screen.getByText("Level 3 · 2 slots")).toBeInTheDocument();
  });

  it("shows a cantrip count against the budget, not a slot count", () => {
    const cantrip = makeSpellbookEntry({ spell: makeSpell({ id: 1, name: "Light", level: 0 }) });
    const spellbook = makeSpellbook({
      classes: [makeClass({ preparedCantrips: 3, budget: { maxCantrips: 4, maxSpells: 9, prepared: true } })],
      prepared: [cantrip],
    });

    render(
      <SpellView
        spellbook={spellbook}
        filters={EMPTY_SPELL_FILTERS}
        expandedIds={new Set()}
        onToggleExpand={vi.fn()}
      />,
    );

    expect(screen.getByText("Cantrips · 3 / 4")).toBeInTheDocument();
  });

  it("renders Pact Magic as its own group labelled with its slot level, alongside ordinary level segments for a Warlock/Wizard", () => {
    const wizardSpell = makeSpellbookEntry({
      spell: makeSpell({ id: 1, name: "Fireball", level: 3 }),
      classId: 1,
    });
    const warlockSpell = makeSpellbookEntry({
      spell: makeSpell({ id: 2, name: "Eldritch Blast", level: 0 }),
      classId: 2,
    });
    const spellbook = makeSpellbook({
      slots: { slotsByLevel: [4, 3, 2, 0, 0, 0, 0, 0, 0], pactSlots: 2, pactSlotLevel: 3 },
      classes: [makeClass({ classId: 1 }), makeClass({ classId: 2, className: "Warlock" })],
      prepared: [wizardSpell, warlockSpell],
    });

    render(
      <SpellView
        spellbook={spellbook}
        filters={EMPTY_SPELL_FILTERS}
        expandedIds={new Set()}
        onToggleExpand={vi.fn()}
      />,
    );

    expect(screen.getByText("Pact Magic · 2 slots (Level 3)")).toBeInTheDocument();
    expect(screen.getByText(/^Level 3/)).toBeInTheDocument();
  });

  it("renders no Pact Magic group when the character has no pact slots", () => {
    const spellbook = makeSpellbook({
      slots: { slotsByLevel: [4, 3, 2, 0, 0, 0, 0, 0, 0], pactSlots: null, pactSlotLevel: null },
    });

    render(
      <SpellView
        spellbook={spellbook}
        filters={EMPTY_SPELL_FILTERS}
        expandedIds={new Set()}
        onToggleExpand={vi.fn()}
      />,
    );

    expect(screen.queryByText(/Pact Magic/)).not.toBeInTheDocument();
  });

  it("narrows to exactly one level segment when filtering to level 3, but keeps the Pact Magic line regardless of filters", () => {
    const lvl1 = makeSpellbookEntry({ spell: makeSpell({ id: 1, name: "Magic Missile", level: 1 }) });
    const lvl3 = makeSpellbookEntry({ spell: makeSpell({ id: 2, name: "Fireball", level: 3 }) });
    const spellbook = makeSpellbook({
      slots: { slotsByLevel: [4, 3, 2, 0, 0, 0, 0, 0, 0], pactSlots: 1, pactSlotLevel: 1 },
      prepared: [lvl1, lvl3],
    });

    render(
      <SpellView
        spellbook={spellbook}
        filters={{ ...EMPTY_SPELL_FILTERS, level: 3 }}
        expandedIds={new Set()}
        onToggleExpand={vi.fn()}
      />,
    );

    expect(screen.queryByText(/^Level 1/)).not.toBeInTheDocument();
    expect(screen.getByText(/^Level 3/)).toBeInTheDocument();
    expect(screen.getByText("Pact Magic · 1 slot (Level 1)")).toBeInTheDocument();
  });

  it("omits the slot count for a levelled segment with zero ordinary slots (pure Warlock)", () => {
    const warlockSpell = makeSpellbookEntry({
      spell: makeSpell({ id: 1, name: "Hex", level: 1 }),
      classId: 2,
    });
    const spellbook = makeSpellbook({
      slots: { slotsByLevel: [0, 0, 0, 0, 0, 0, 0, 0, 0], pactSlots: 1, pactSlotLevel: 1 },
      classes: [makeClass({ classId: 2, className: "Warlock" })],
      prepared: [warlockSpell],
    });

    render(
      <SpellView
        spellbook={spellbook}
        filters={EMPTY_SPELL_FILTERS}
        expandedIds={new Set()}
        onToggleExpand={vi.fn()}
      />,
    );

    expect(screen.getByText("Level 1")).toBeInTheDocument();
    expect(screen.queryByText(/Level 1 ·/)).not.toBeInTheDocument();
    expect(screen.getByText("Pact Magic · 1 slot (Level 1)")).toBeInTheDocument();
  });

  it("renders no segment at all for a level with no prepared spells", () => {
    const lvl1 = makeSpellbookEntry({ spell: makeSpell({ id: 1, name: "Magic Missile", level: 1 }) });
    const spellbook = makeSpellbook({ prepared: [lvl1] });

    render(
      <SpellView
        spellbook={spellbook}
        filters={EMPTY_SPELL_FILTERS}
        expandedIds={new Set()}
        onToggleExpand={vi.fn()}
      />,
    );

    expect(screen.queryByText(/^Level 2/)).not.toBeInTheDocument();
    expect(screen.queryByText(/^Cantrips/)).not.toBeInTheDocument();
  });

  it("renders only prepared entries, never available ones", () => {
    const preparedEntry = makeSpellbookEntry({ spell: makeSpell({ id: 1, name: "Fireball" }) });
    const availableOnly = makeSpellbookEntry({ spell: makeSpell({ id: 2, name: "Ice Storm" }) });
    const spellbook = makeSpellbook({ prepared: [preparedEntry], available: [preparedEntry, availableOnly] });

    render(
      <SpellView
        spellbook={spellbook}
        filters={EMPTY_SPELL_FILTERS}
        expandedIds={new Set()}
        onToggleExpand={vi.fn()}
      />,
    );

    expect(screen.getByText("Fireball")).toBeInTheDocument();
    expect(screen.queryByText("Ice Storm")).not.toBeInTheDocument();
  });

  // R1: identity is (spell.id, classId) -- the same spell prepared through
  // two classes is two rows, each independently expandable.
  it("renders a spell prepared through two classes as two rows with independent expansion and their own DC", () => {
    const wizardSpellcasting = { saveDC: 15, attackBonus: 7, calculated: true };
    const sorcererSpellcasting = { saveDC: 13, attackBonus: 5, calculated: true };
    const wizardEntry = makeSpellbookEntry({
      spell: makeSpell({ id: 5, name: "Fireball", level: 3, attackRoll: false, saveAbility: "DEX" }),
      classId: 1,
    });
    const sorcererEntry = makeSpellbookEntry({
      spell: makeSpell({ id: 5, name: "Fireball", level: 3, attackRoll: false, saveAbility: "DEX" }),
      classId: 2,
    });
    const spellbook = makeSpellbook({
      classes: [
        makeClass({ classId: 1, className: "Wizard", spellcasting: wizardSpellcasting }),
        makeClass({ classId: 2, className: "Sorcerer", spellcasting: sorcererSpellcasting }),
      ],
      prepared: [wizardEntry, sorcererEntry],
    });

    render(
      <SpellView
        spellbook={spellbook}
        filters={EMPTY_SPELL_FILTERS}
        expandedIds={new Set(["5:1"])}
        onToggleExpand={vi.fn()}
      />,
    );

    expect(screen.getAllByText("Fireball")).toHaveLength(2);
    // The wizard row (5:1) is expanded, the sorcerer row (5:2) is not --
    // proven by exactly one description rendering.
    expect(screen.getAllByText(wizardEntry.spell.description)).toHaveLength(1);
    // Each row shows its own class's DC.
    expect(screen.getByText("DEX 15")).toBeInTheDocument();
    expect(screen.getByText("DEX 13")).toBeInTheDocument();
  });

  it("calls onToggleExpand with the entry's (spell.id, classId) key when the row name is clicked", () => {
    const entry = makeSpellbookEntry({ spell: makeSpell({ id: 8, name: "Fireball" }), classId: 4 });
    const onToggleExpand = vi.fn();
    const spellbook = makeSpellbook({ prepared: [entry] });

    render(
      <SpellView
        spellbook={spellbook}
        filters={EMPTY_SPELL_FILTERS}
        expandedIds={new Set()}
        onToggleExpand={onToggleExpand}
      />,
    );

    screen.getByText("Fireball").click();
    expect(onToggleExpand).toHaveBeenCalledWith("8:4");
  });

  // R6: showCast is true for a levelled spell, and Use never shows here --
  // no data source for limited-use spells in this payload.
  it("shows Cast for a levelled prepared spell and never shows Use", () => {
    const entry = makeSpellbookEntry({ spell: makeSpell({ id: 1, name: "Fireball", level: 3 }) });
    const spellbook = makeSpellbook({ prepared: [entry] });

    render(
      <SpellView
        spellbook={spellbook}
        filters={EMPTY_SPELL_FILTERS}
        expandedIds={new Set([`${entry.spell.id}:${entry.classId}`])}
        onToggleExpand={vi.fn()}
      />,
    );

    expect(screen.getByTestId("spell-cast")).toBeInTheDocument();
    expect(screen.queryByTestId("spell-use")).not.toBeInTheDocument();
  });

  // A9 (Task 5 ruling R6): a class-less legacy row counts toward no budget,
  // so "Cantrips · 1 / 4" can sit above two cantrip rows. That's correct --
  // the marker is what makes it legible.
  it("marks a class-less prepared entry 'Not linked to a class', and leaves a linked one unmarked", () => {
    const linked = makeSpellbookEntry({ spell: makeSpell({ id: 1, name: "Light", level: 0 }), classId: 1 });
    const legacy = makeSpellbookEntry({
      spell: makeSpell({ id: 2, name: "Mage Hand", level: 0 }),
      classId: null,
      className: null,
    });
    const spellbook = makeSpellbook({
      classes: [makeClass({ classId: 1, preparedCantrips: 1, budget: { maxCantrips: 4, maxSpells: 9, prepared: true } })],
      prepared: [linked, legacy],
    });

    render(
      <SpellView
        spellbook={spellbook}
        filters={EMPTY_SPELL_FILTERS}
        expandedIds={new Set()}
        onToggleExpand={vi.fn()}
      />,
    );

    expect(screen.getByText("Cantrips · 1 / 4")).toBeInTheDocument();
    const rows = screen.getAllByTestId("spell-row");
    expect(rows).toHaveLength(2);
    const legacyRow = rows.find((row) => within(row).queryByText("Mage Hand"));
    const linkedRow = rows.find((row) => within(row).queryByText("Light"));
    expect(within(legacyRow!).getByText("Not linked to a class")).toBeInTheDocument();
    expect(within(linkedRow!).queryByText("Not linked to a class")).not.toBeInTheDocument();
  });

  it("does not show Cast for a cantrip", () => {
    const entry = makeSpellbookEntry({ spell: makeSpell({ id: 1, name: "Light", level: 0 }) });
    const spellbook = makeSpellbook({ prepared: [entry] });

    render(
      <SpellView
        spellbook={spellbook}
        filters={EMPTY_SPELL_FILTERS}
        expandedIds={new Set([`${entry.spell.id}:${entry.classId}`])}
        onToggleExpand={vi.fn()}
      />,
    );

    expect(screen.queryByTestId("spell-cast")).not.toBeInTheDocument();
  });

  // I1: a non-caster (Tiefling-Barbarian/Magic-Initiate) has nowhere else on
  // the default pane to see a species/feat grant -- the Granted section
  // (shared with SpellSelectionView's) now renders here too.
  describe("Granted section (I1)", () => {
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

    it("renders every granted row, even with no prepared spells at all", () => {
      const granted = [makeGrantedSpell({ spellEffectId: 9, spellName: "Misty Step", accessType: "PERMANENT", maxUses: null, regainAt: null, used: null })];
      const spellbook = makeSpellbook({ caster: false, prepared: [], granted });

      render(
        <SpellView spellbook={spellbook} filters={EMPTY_SPELL_FILTERS} expandedIds={new Set()} onToggleExpand={vi.fn()} />,
      );

      const section = screen.getByTestId("selection-granted");
      expect(within(section).getByText("Misty Step")).toBeInTheDocument();
    });

    it("shows hexagons and spends through the counters prop for a LIMITED granted row", () => {
      const limited = makeGrantedSpell({ spellEffectId: 9, accessType: "LIMITED", maxUses: 2, used: 1 });
      const spend = vi.fn();
      const counters = fakeCounters({
        usedFor: (key) => (key === spellEffectCounterKey(9, null) ? 1 : undefined),
        spend,
      });
      const spellbook = makeSpellbook({ caster: false, granted: [limited] });

      render(
        <SpellView
          spellbook={spellbook}
          filters={EMPTY_SPELL_FILTERS}
          expandedIds={new Set()}
          onToggleExpand={vi.fn()}
          counters={counters}
        />,
      );

      const row = within(screen.getByTestId("selection-granted")).getByTestId("granted-row");
      expect(within(row).getAllByTestId("use-hexagon")).toHaveLength(2);

      fireEvent.click(within(row).getByTestId("granted-use"));
      expect(spend).toHaveBeenCalledWith(spellEffectCounterKey(9, null), limited.useCost);
    });

    it("renders no Granted section when there are no granted rows", () => {
      const spellbook = makeSpellbook({ granted: [] });
      render(
        <SpellView spellbook={spellbook} filters={EMPTY_SPELL_FILTERS} expandedIds={new Set()} onToggleExpand={vi.fn()} />,
      );

      expect(screen.queryByTestId("selection-granted")).not.toBeInTheDocument();
    });
  });
});
