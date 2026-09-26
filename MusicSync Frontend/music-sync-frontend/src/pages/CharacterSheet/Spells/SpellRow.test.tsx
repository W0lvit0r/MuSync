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

  // R2 / review round 2 (F1): a native `disabled` button drops out of the
  // tab order, so a screen-reader user tabbing through the list would skip
  // straight past it and never hear the reason. `aria-disabled` keeps it
  // focusable while still blocking the click and still exposing the reason.
  it("F1: with disabledReason set, the button is aria-disabled (not natively disabled), stays focusable, blocks the click, and exposes the reason as its accessible description", () => {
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

    expect(button).not.toHaveAttribute("disabled");
    expect(button).toHaveAttribute("aria-disabled", "true");

    button.focus();
    expect(button).toBe(document.activeElement);

    fireEvent.click(button);
    expect(onClick).not.toHaveBeenCalled();

    expect(
      screen.getByText("This spell has no recognised class to prepare it through."),
    ).toBeInTheDocument();
    expect(button).toHaveAccessibleDescription(
      "This spell has no recognised class to prepare it through.",
    );
  });

  it("Cast and Use render in the expanded row when asked for, do nothing when clicked, and clicking one does not collapse the row", () => {
    const entry = makeSpellbookEntry();
    const onToggleExpand = vi.fn();
    render(
      <SpellRow
        entry={entry}
        expanded={true}
        onToggleExpand={onToggleExpand}
        spellcasting={null}
        showCast={true}
        showUse={true}
      />,
    );

    expect(screen.getByText(entry.spell.description)).toBeInTheDocument();

    fireEvent.click(screen.getByText("Cast"));
    fireEvent.click(screen.getByText("Use"));

    expect(onToggleExpand).not.toHaveBeenCalled();
    expect(screen.getByText(entry.spell.description)).toBeInTheDocument();
  });

  // R6: both default to false -- an inert button only appears where a
  // parent explicitly asks for it.
  it("renders neither Cast nor Use when showCast/showUse are left unset", () => {
    const entry = makeSpellbookEntry();
    render(<SpellRow entry={entry} expanded={true} onToggleExpand={vi.fn()} spellcasting={null} />);

    expect(screen.queryByTestId("spell-cast")).not.toBeInTheDocument();
    expect(screen.queryByTestId("spell-use")).not.toBeInTheDocument();
  });

  it("renders Cast without Use, and Use without Cast, independently", () => {
    const entry = makeSpellbookEntry();
    const { unmount } = render(
      <SpellRow entry={entry} expanded={true} onToggleExpand={vi.fn()} spellcasting={null} showCast={true} />,
    );
    expect(screen.getByTestId("spell-cast")).toBeInTheDocument();
    expect(screen.queryByTestId("spell-use")).not.toBeInTheDocument();
    unmount();

    render(
      <SpellRow entry={entry} expanded={true} onToggleExpand={vi.fn()} spellcasting={null} showUse={true} />,
    );
    expect(screen.getByTestId("spell-use")).toBeInTheDocument();
    expect(screen.queryByTestId("spell-cast")).not.toBeInTheDocument();
  });

  // F2: the name button has to point at what it expands, not just say
  // whether it's expanded.
  it("F2: the name button's aria-controls points at the details region's id", () => {
    const entry = makeSpellbookEntry();
    render(<SpellRow entry={entry} expanded={true} onToggleExpand={vi.fn()} spellcasting={null} />);

    const nameButton = screen.getByText(entry.spell.name);
    const controlsId = nameButton.getAttribute("aria-controls");
    expect(controlsId).toBeTruthy();

    const details = document.getElementById(controlsId as string);
    expect(details).not.toBeNull();
    expect(details).toHaveTextContent(entry.spell.description);
  });

  // F3: today nothing inside SpellRow itself toggles on a bubbling click --
  // only the name button does, and the arrow/Cast/Use buttons are its
  // siblings, not nested inside it. The guards exist for when Tasks 5-6 put
  // rows inside a clickable container (the same shape ActionSegment's own
  // guard protects against). This proves the guards actually stop that
  // bubble reaching an ancestor's handler, which no earlier test exercised.
  it("F3: stopPropagation on the arrow, Cast and Use buttons keeps a click from reaching an ancestor's onClick", () => {
    const entry = makeSpellbookEntry();
    const ancestorClick = vi.fn();
    render(
      <div onClick={ancestorClick}>
        <SpellRow
          entry={entry}
          expanded={true}
          onToggleExpand={vi.fn()}
          spellcasting={null}
          action={{ direction: "prepare", pending: false, onClick: vi.fn() }}
          showCast={true}
          showUse={true}
        />
      </div>,
    );

    fireEvent.click(screen.getByTestId("spell-action"));
    fireEvent.click(screen.getByText("Cast"));
    fireEvent.click(screen.getByText("Use"));

    expect(ancestorClick).not.toHaveBeenCalled();
  });

  // F4: identity-derived ids (spell.id + classId) collide once the same
  // entry is rendered twice on one screen, which A1 makes a real case (a
  // prepared spell sits in both `available` and `prepared`). useId() keeps
  // every instance's ids unique regardless.
  it("F4: two SpellRows for the same entry get different aria-describedby ids", () => {
    const entry = makeSpellbookEntry();
    const action = { direction: "prepare" as const, pending: false, onClick: vi.fn(), disabledReason: "No class." };
    render(
      <>
        <SpellRow entry={entry} expanded={false} onToggleExpand={vi.fn()} spellcasting={null} action={action} />
        <SpellRow entry={entry} expanded={false} onToggleExpand={vi.fn()} spellcasting={null} action={action} />
      </>,
    );

    const [firstButton, secondButton] = screen.getAllByTestId("spell-action");
    const firstId = firstButton.getAttribute("aria-describedby");
    const secondId = secondButton.getAttribute("aria-describedby");

    expect(firstId).toBeTruthy();
    expect(secondId).toBeTruthy();
    expect(firstId).not.toBe(secondId);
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

  // spells-e4 Task 5 ruling R4: the parent picks the arrow's accessible name
  // so a known caster hears "Learn"/"Forget", never "Prepare".
  describe("action label", () => {
    it("uses the action's label as the button's accessible name when provided", () => {
      const entry = makeSpellbookEntry();
      render(
        <SpellRow
          entry={entry}
          expanded={false}
          onToggleExpand={vi.fn()}
          spellcasting={null}
          action={{ direction: "prepare", pending: false, onClick: vi.fn(), label: "Learn Fireball" }}
        />,
      );

      expect(screen.getByTestId("spell-action")).toHaveAccessibleName("Learn Fireball");
    });

    it("keeps the default name when no label is provided", () => {
      const entry = makeSpellbookEntry();
      render(
        <SpellRow
          entry={entry}
          expanded={false}
          onToggleExpand={vi.fn()}
          spellcasting={null}
          action={{ direction: "unprepare", pending: false, onClick: vi.fn() }}
        />,
      );

      expect(screen.getByTestId("spell-action")).toHaveAccessibleName("Unprepare");
    });
  });

  // A9 / Task 5 ruling R6.
  describe("unlinked marker", () => {
    it("shows 'Not linked to a class' when unlinked is true", () => {
      const entry = makeSpellbookEntry({ classId: null, className: null });
      render(<SpellRow entry={entry} expanded={false} onToggleExpand={vi.fn()} spellcasting={null} unlinked />);

      expect(screen.getByTestId("spell-unlinked")).toHaveTextContent("Not linked to a class");
    });

    it("renders nothing when unlinked is false or unset", () => {
      const entry = makeSpellbookEntry();
      const { rerender } = render(
        <SpellRow entry={entry} expanded={false} onToggleExpand={vi.fn()} spellcasting={null} />,
      );
      expect(screen.queryByTestId("spell-unlinked")).not.toBeInTheDocument();

      rerender(
        <SpellRow entry={entry} expanded={false} onToggleExpand={vi.fn()} spellcasting={null} unlinked={false} />,
      );
      expect(screen.queryByTestId("spell-unlinked")).not.toBeInTheDocument();
      expect(screen.queryByText("Not linked to a class")).not.toBeInTheDocument();
    });
  });

  // E2 sheet-parity Task 9: the "Expanded list" pill (also reused for other
  // badge text by the parent -- this component just renders whatever string
  // it's handed).
  describe("badge (Task 9)", () => {
    it("renders the given badge text next to the name", () => {
      const entry = makeSpellbookEntry({ spell: makeSpell({ name: "Guidance" }) });
      render(
        <SpellRow entry={entry} expanded={false} onToggleExpand={vi.fn()} spellcasting={null} badge="Expanded list" />,
      );
      expect(screen.getByTestId("spell-badge")).toHaveTextContent("Expanded list");
    });

    it("renders no badge when unset", () => {
      const entry = makeSpellbookEntry();
      render(<SpellRow entry={entry} expanded={false} onToggleExpand={vi.fn()} spellcasting={null} />);
      expect(screen.queryByTestId("spell-badge")).not.toBeInTheDocument();
    });
  });
});
