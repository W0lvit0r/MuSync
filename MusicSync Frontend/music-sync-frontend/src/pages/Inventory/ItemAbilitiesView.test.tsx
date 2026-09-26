import { describe, it, expect } from "vitest";
import { render, screen, within } from "@testing-library/react";
import ItemAbilitiesView from "./ItemAbilitiesView";
import { buildEffectLookups } from "@/pages/DmSpace/effectUtils";
import { makeAction, makeItem, makePassive, makeWeaponItem } from "@/test/itemFixtures";

const lookups = buildEffectLookups([], [{ id: 42, campaignId: null, name: "Light", level: 0 }]);

const cloak = makeItem({
  name: "Cloak",
  isAttunable: true,
  actions: [
    makeAction({
      id: 2, name: "Vanish", description: "Turn invisible.",
      actionType: "BONUS_ACTION", requiresAttunement: true,
    }),
    makeAction({
      id: 3, name: "Blink", description: "Step through the Ethereal Plane.",
      parentActionId: 2, requiresAttunement: true,
    }),
  ],
  passives: [
    makePassive({
      id: 1, name: "Glow", description: "Sheds light.",
      effects: [{ id: 5, effectType: "SPELL", spellId: 42, accessType: "PERMANENT", maxUses: null, regainAt: null }],
    }),
    makePassive({ id: 4, name: "Protection", description: "+1 AC.", requiresAttunement: true }),
  ],
});

describe("ItemAbilitiesView", () => {
  it("renders nothing for an item without abilities", () => {
    const { container } = render(<ItemAbilitiesView item={makeItem()} lookups={lookups} />);
    expect(container).toBeEmptyDOMElement();
  });

  it("groups abilities into Always and When attuned", () => {
    render(<ItemAbilitiesView item={cloak} lookups={lookups} />);
    const always = screen.getByRole("region", { name: "Always" });
    const attuned = screen.getByRole("region", { name: "When attuned" });
    expect(within(always).getByText("Glow")).toBeInTheDocument();
    expect(within(always).getByText("Light — permanent")).toBeInTheDocument();
    expect(within(attuned).getByText("Protection")).toBeInTheDocument();
    expect(within(attuned).getByText("Bonus action — Vanish")).toBeInTheDocument();
    expect(within(attuned).getByText("Turn invisible.")).toBeInTheDocument();
    expect(within(attuned).getByText("Action — Blink").closest("div")).toHaveClass("pl-4");
    expect(within(attuned).getByText("Step through the Ethereal Plane.")).toBeInTheDocument();
  });

  it("marks the attuned group inactive when the entry isn't attuned", () => {
    render(<ItemAbilitiesView item={cloak} attuned={false} lookups={lookups} />);
    expect(screen.getByText("(inactive — not attuned)")).toBeInTheDocument();
    expect(screen.getByRole("region", { name: "When attuned" })).toHaveClass("opacity-50");
  });

  it("does not mark the group when attuned or outside an inventory", () => {
    const { rerender } = render(<ItemAbilitiesView item={cloak} attuned lookups={lookups} />);
    expect(screen.queryByText("(inactive — not attuned)")).not.toBeInTheDocument();
    rerender(<ItemAbilitiesView item={cloak} lookups={lookups} />);
    expect(screen.queryByText("(inactive — not attuned)")).not.toBeInTheDocument();
  });

  it("shows the weapon attack with its details first", () => {
    render(<ItemAbilitiesView item={makeWeaponItem()} lookups={lookups} />);
    expect(screen.getByText("Weapon attack")).toBeInTheDocument();
    expect(screen.getByText("STR +1 · 5 ft · 1d8 + 1 slashing + 1d6 fire")).toBeInTheDocument();
  });
});
