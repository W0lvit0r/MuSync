import { describe, it, expect } from "vitest";
import { render, screen, within } from "@testing-library/react";
import ItemDetailsBody from "./ItemDetailsBody";
import { buildEffectLookups } from "@/pages/DmSpace/effectUtils";
import { makeArmorItem, makeItem, makePassive, makeWeaponItem } from "@/test/itemFixtures";

const lookups = buildEffectLookups([], []);

describe("ItemDetailsBody", () => {
  it("shows kind, rarity, attunement, value, weight and description", () => {
    render(
      <ItemDetailsBody
        item={makeItem({ description: "A cloak.", rarity: "UNCOMMON", isAttunable: true, value: 500, weight: 1, itemType: "MAGIC_ITEMS" })}
        lookups={lookups}
      />,
    );
    expect(screen.getByText("General · Magic Items")).toBeInTheDocument();
    expect(screen.getByText("Uncommon")).toBeInTheDocument();
    expect(screen.getByText("Requires attunement")).toBeInTheDocument();
    expect(screen.getByText("500 gp · 1 lb")).toBeInTheDocument();
    expect(screen.getByText("A cloak.")).toBeInTheDocument();
  });

  it("lists armor stats", () => {
    render(<ItemDetailsBody item={makeArmorItem()} lookups={lookups} />);
    const stats = screen.getByRole("list", { name: "Armor stats" });
    expect(within(stats).getByText("Base AC").nextSibling).toHaveTextContent("12");
    expect(within(stats).getByText("Ability").nextSibling).toHaveTextContent("DEX (no cap)");
    expect(within(stats).getByText("Flat bonus").nextSibling).toHaveTextContent("+1");
    expect(within(stats).getByText("STR requirement").nextSibling).toHaveTextContent("None");
  });

  it("lists weapon stats including versatile damage and mastery", () => {
    render(<ItemDetailsBody item={makeWeaponItem()} lookups={lookups} />);
    const stats = screen.getByRole("list", { name: "Weapon stats" });
    expect(within(stats).getByText("Damage").nextSibling).toHaveTextContent("1d8 + 1 slashing + 1d6 fire");
    expect(within(stats).getByText("Versatile", { selector: "span.text-gray-500" }).nextSibling).toHaveTextContent("1d10");
    expect(within(stats).getByText("Range").nextSibling).toHaveTextContent("Melee");
    expect(within(stats).getByText("Mastery").nextSibling).toHaveTextContent("Vex");
  });

  it("shows a dash for weapon mastery when the weapon has none", () => {
    const weaponItem = makeWeaponItem();
    const noMasteryItem = {
      ...weaponItem,
      weapon: { ...weaponItem.weapon!, mastery: null },
    };
    render(<ItemDetailsBody item={noMasteryItem} lookups={lookups} />);
    const stats = screen.getByRole("list", { name: "Weapon stats" });
    expect(within(stats).getByText("Mastery").nextSibling).toHaveTextContent("—");
  });

  it("can hide the abilities", () => {
    const item = makeItem({ passives: [makePassive({ name: "Glow" })] });
    const { rerender } = render(<ItemDetailsBody item={item} lookups={lookups} />);
    expect(screen.getByText("Glow")).toBeInTheDocument();
    rerender(<ItemDetailsBody item={item} lookups={lookups} showAbilities={false} />);
    expect(screen.queryByText("Glow")).not.toBeInTheDocument();
  });
});
