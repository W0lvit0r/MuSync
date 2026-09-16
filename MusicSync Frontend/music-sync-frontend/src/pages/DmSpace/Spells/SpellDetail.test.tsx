import { describe, it, expect, vi } from "vitest";
import { fireEvent, render, screen } from "@testing-library/react";
import SpellDetail from "./SpellDetail";
import { makeSpell } from "@/test/spellFixtures";

function valueOf(label: string) {
  return screen.getByText(label).nextElementSibling?.textContent;
}

describe("SpellDetail", () => {
  it("shows a global spell's details and offers Copy as homebrew", () => {
    const spell = makeSpell();
    const onCopy = vi.fn();
    render(<SpellDetail spell={spell} onEdit={vi.fn()} onCopy={onCopy} />);

    expect(screen.getByRole("heading", { name: "Fireball" })).toBeInTheDocument();
    expect(screen.getByText("Level 3 evocation")).toBeInTheDocument();
    expect(valueOf("Casting Time")).toBe("1 Action");
    expect(valueOf("Range")).toBe("150 ft");
    expect(valueOf("Area")).toBe("20-ft Sphere");
    expect(valueOf("Components")).toBe("V, S, M (A tiny ball of bat guano and sulfur.)");
    expect(valueOf("Duration")).toBe("Instantaneous");
    expect(screen.getByText(spell.description)).toBeInTheDocument();
    expect(screen.getByText("At Higher Levels")).toBeInTheDocument();
    expect(screen.queryByText("Homebrew")).not.toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Edit" })).not.toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "Copy as homebrew" }));
    expect(onCopy).toHaveBeenCalledWith(spell);
  });

  it("offers Edit for a homebrew spell", () => {
    const spell = makeSpell({ id: 9, campaignId: 7, name: "Zap" });
    const onEdit = vi.fn();
    render(<SpellDetail spell={spell} onEdit={onEdit} onCopy={vi.fn()} />);

    expect(screen.getByText("Homebrew")).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Copy as homebrew" })).not.toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "Edit" }));
    expect(onEdit).toHaveBeenCalledWith(spell);
  });

  it("describes ritual cantrips and omits empty sections", () => {
    render(
      <SpellDetail
        spell={makeSpell({
          level: 0,
          school: "DIVINATION",
          ritual: true,
          areaOfEffectShape: "NONE",
          areaOfEffectSize: null,
          higherLevelDescription: null,
        })}
        onEdit={vi.fn()}
        onCopy={vi.fn()}
      />,
    );

    expect(screen.getByText("Divination cantrip (ritual)")).toBeInTheDocument();
    expect(screen.queryByText("Area")).not.toBeInTheDocument();
    expect(screen.queryByText("At Higher Levels")).not.toBeInTheDocument();
  });
});
