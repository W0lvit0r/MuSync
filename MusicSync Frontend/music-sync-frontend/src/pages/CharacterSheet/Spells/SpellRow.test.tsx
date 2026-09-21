import { describe, expect, it, vi } from "vitest";
import { fireEvent, render, screen } from "@testing-library/react";
import { makeSpell, makeSpellbookEntry } from "@/test/spellFixtures";
import { SpellDamage } from "@/types/SpellsTypes";
import SpellRow from "./SpellRow";

function makeDamage(overrides: Partial<SpellDamage> = {}): SpellDamage {
  return {
    id: null,
    die: "NONE",
    amount: 0,
    baseDamage: null,
    damageType: "FIRE",
    valueSource: "FLAT",
    abilityRef: null,
    castQuantity: null,
    ...overrides,
  };
}

describe("SpellRow", () => {
  it("shows name, casting-time abbreviation, school and mechanics figures in the collapsed row", () => {
    const entry = makeSpellbookEntry({
      spell: makeSpell({
        name: "Fireball",
        castingTime: "ACTION",
        school: "EVOCATION",
        attackRoll: false,
        saveAbility: "DEX",
      }),
    });

    render(
      <SpellRow
        entry={entry}
        expanded={false}
        onToggleExpand={vi.fn()}
        spellcasting={{ saveDC: 15, attackBonus: 7, calculated: true }}
      />,
    );

    expect(screen.getByText("Fireball")).toBeInTheDocument();
    expect(screen.getByText("A")).toBeInTheDocument();
    expect(screen.getByText("Evocation")).toBeInTheDocument();
    expect(screen.getByText("DEX 15")).toBeInTheDocument();
  });

  it("abbreviates BONUS_ACTION and REACTION correctly", () => {
    const bonus = makeSpellbookEntry({ spell: makeSpell({ castingTime: "BONUS_ACTION" }) });
    const { unmount } = render(
      <SpellRow entry={bonus} expanded={false} onToggleExpand={vi.fn()} spellcasting={null} />,
    );
    expect(screen.getByText("BA")).toBeInTheDocument();
    unmount();

    const reaction = makeSpellbookEntry({ spell: makeSpell({ castingTime: "REACTION" }) });
    render(<SpellRow entry={reaction} expanded={false} onToggleExpand={vi.fn()} spellcasting={null} />);
    expect(screen.getByText("R")).toBeInTheDocument();
  });

  it("clicking the name expands the row to show the description, and again collapses it", () => {
    const entry = makeSpellbookEntry({
      spell: makeSpell({ description: "A bright streak flashes from your pointing finger." }),
    });
    const onToggleExpand = vi.fn();
    const { rerender } = render(
      <SpellRow entry={entry} expanded={false} onToggleExpand={onToggleExpand} spellcasting={null} />,
    );

    expect(screen.queryByText(entry.spell.description)).not.toBeInTheDocument();

    fireEvent.click(screen.getByText("Fireball"));
    expect(onToggleExpand).toHaveBeenCalledTimes(1);

    rerender(<SpellRow entry={entry} expanded={true} onToggleExpand={onToggleExpand} spellcasting={null} />);
    expect(screen.getByText(entry.spell.description)).toBeInTheDocument();

    fireEvent.click(screen.getByText("Fireball"));
    expect(onToggleExpand).toHaveBeenCalledTimes(2);
  });

  it("shows the upcast section when higherLevelDescription is present", () => {
    const entry = makeSpellbookEntry({
      spell: makeSpell({ higherLevelDescription: "The damage increases by 1d6." }),
    });
    render(<SpellRow entry={entry} expanded={true} onToggleExpand={vi.fn()} spellcasting={null} />);

    expect(screen.getByTestId("spell-upcast")).toBeInTheDocument();
    expect(screen.getByText("The damage increases by 1d6.")).toBeInTheDocument();
  });

  it("renders no upcast section at all when higherLevelDescription is null", () => {
    const entry = makeSpellbookEntry({ spell: makeSpell({ higherLevelDescription: null }) });
    render(<SpellRow entry={entry} expanded={true} onToggleExpand={vi.fn()} spellcasting={null} />);

    expect(screen.queryByTestId("spell-upcast")).not.toBeInTheDocument();
  });

  it("renders no upcast section when higherLevelDescription is an empty string", () => {
    const entry = makeSpellbookEntry({ spell: makeSpell({ higherLevelDescription: "" }) });
    render(<SpellRow entry={entry} expanded={true} onToggleExpand={vi.fn()} spellcasting={null} />);

    expect(screen.queryByTestId("spell-upcast")).not.toBeInTheDocument();
  });

  it("renders no damage element for a spell with no damage", () => {
    const entry = makeSpellbookEntry({ spell: makeSpell({ damages: [] }), resolved: null });
    render(<SpellRow entry={entry} expanded={false} onToggleExpand={vi.fn()} spellcasting={null} />);

    expect(screen.queryByTestId("spell-damage")).not.toBeInTheDocument();
  });

  it("renders a damage element for a spell with damage", () => {
    const entry = makeSpellbookEntry({
      spell: makeSpell({ damages: [makeDamage({ die: "D6", amount: 8, valueSource: "FLAT" })] }),
      resolved: null,
    });
    render(<SpellRow entry={entry} expanded={false} onToggleExpand={vi.fn()} spellcasting={null} />);

    expect(screen.getByTestId("spell-damage")).toHaveTextContent("8d6");
  });

  it("renders two mechanics figures for a both-attack-and-save spell", () => {
    const entry = makeSpellbookEntry({
      spell: makeSpell({ attackRoll: true, saveAbility: "CON" }),
    });
    render(
      <SpellRow
        entry={entry}
        expanded={false}
        onToggleExpand={vi.fn()}
        spellcasting={{ saveDC: 15, attackBonus: 7, calculated: true }}
      />,
    );

    expect(screen.getAllByTestId("spell-mechanic")).toHaveLength(2);
  });

  it("renders no arrow button when action is undefined", () => {
    const entry = makeSpellbookEntry();
    render(<SpellRow entry={entry} expanded={false} onToggleExpand={vi.fn()} spellcasting={null} />);

    expect(screen.queryByTestId("spell-action")).not.toBeInTheDocument();
  });

  it("with action set, renders the button, calls onClick, and disables it while pending", () => {
    const entry = makeSpellbookEntry();
    const onClick = vi.fn();
    const { rerender } = render(
      <SpellRow
        entry={entry}
        expanded={false}
        onToggleExpand={vi.fn()}
        spellcasting={null}
        action={{ direction: "prepare", pending: false, onClick }}
      />,
    );

    const button = screen.getByTestId("spell-action");
    expect(button).toBeEnabled();
    fireEvent.click(button);
    expect(onClick).toHaveBeenCalledTimes(1);

    rerender(
      <SpellRow
        entry={entry}
        expanded={false}
        onToggleExpand={vi.fn()}
        spellcasting={null}
        action={{ direction: "prepare", pending: true, onClick }}
      />,
    );
    expect(screen.getByTestId("spell-action")).toBeDisabled();
  });

  it("clicking the action button does not also toggle the row", () => {
    const entry = makeSpellbookEntry();
    const onToggleExpand = vi.fn();
    render(
      <SpellRow
        entry={entry}
        expanded={false}
        onToggleExpand={onToggleExpand}
        spellcasting={null}
        action={{ direction: "prepare", pending: false, onClick: vi.fn() }}
      />,
    );

    fireEvent.click(screen.getByTestId("spell-action"));
    expect(onToggleExpand).not.toHaveBeenCalled();
  });

  it("R2: with disabledReason set, the button is disabled, clicking it does nothing, and the reason is reachable", () => {
    const entry = makeSpellbookEntry();
    const onClick = vi.fn();
    render(
      <SpellRow
        entry={entry}
        expanded={false}
        onToggleExpand={vi.fn()}
        spellcasting={null}
        action={{
          direction: "prepare",
          pending: false,
          onClick,
          disabledReason: "This spell has no recognised class to prepare it through.",
        }}
      />,
    );

    const button = screen.getByTestId("spell-action");
    expect(button).toBeDisabled();
    fireEvent.click(button);
    expect(onClick).not.toHaveBeenCalled();

    expect(screen.getByText("This spell has no recognised class to prepare it through.")).toBeInTheDocument();
    const describedBy = button.getAttribute("aria-describedby");
    expect(describedBy).toBeTruthy();
    expect(document.getElementById(describedBy as string)).toHaveTextContent(
      "This spell has no recognised class to prepare it through.",
    );
  });

  it("Cast and Use render in the expanded row and do nothing when clicked, and clicking one does not collapse the row", () => {
    const entry = makeSpellbookEntry();
    const onToggleExpand = vi.fn();
    render(<SpellRow entry={entry} expanded={true} onToggleExpand={onToggleExpand} spellcasting={null} />);

    expect(screen.getByText(entry.spell.description)).toBeInTheDocument();

    fireEvent.click(screen.getByText("Cast"));
    fireEvent.click(screen.getByText("Use"));

    expect(onToggleExpand).not.toHaveBeenCalled();
    expect(screen.getByText(entry.spell.description)).toBeInTheDocument();
  });

  describe("R1: the change trail in the collapsed row", () => {
    it("shows the trail with a name, visible without expanding", () => {
      const entry = makeSpellbookEntry({
        changedByNonOwner: true,
        changedByName: "Alice",
        changedAt: "2026-09-20T00:00:00Z",
      });
      render(<SpellRow entry={entry} expanded={false} onToggleExpand={vi.fn()} spellcasting={null} />);

      expect(screen.getByTestId("spell-trail")).toHaveTextContent(/^Changed by Alice/);
    });

    it("shows 'Changed by someone else' when the name is null", () => {
      const entry = makeSpellbookEntry({ changedByNonOwner: true, changedByName: null, changedAt: null });
      render(<SpellRow entry={entry} expanded={false} onToggleExpand={vi.fn()} spellcasting={null} />);

      expect(screen.getByText("Changed by someone else")).toBeInTheDocument();
    });

    it("renders nothing when changedByNonOwner is false", () => {
      const entry = makeSpellbookEntry({ changedByNonOwner: false });
      render(<SpellRow entry={entry} expanded={false} onToggleExpand={vi.fn()} spellcasting={null} />);

      expect(screen.queryByTestId("spell-trail")).not.toBeInTheDocument();
    });

    it("never renders the word 'Unknown'", () => {
      const entry = makeSpellbookEntry({ changedByNonOwner: true, changedByName: null, changedAt: null });
      render(<SpellRow entry={entry} expanded={false} onToggleExpand={vi.fn()} spellcasting={null} />);

      expect(screen.queryByText(/Unknown/)).not.toBeInTheDocument();
    });
  });
});
