import { describe, expect, it } from "vitest";
import { render, screen } from "@testing-library/react";
import { makeAction, makeWeaponItem } from "@/test/itemFixtures";
import { ActionDTO } from "@/types/ClassesTypes";
import { CharacterActionDTO, WeaponStatsDTO } from "@/types/InventoryTypes";
import AttackRow from "./AttackRow";

function makeRow(action: Partial<ActionDTO> = {}): CharacterActionDTO {
  return {
    sourceType: "ITEM",
    inventoryEntryId: 31,
    catalogItemId: 414,
    itemName: "Ember Longsword",
    featureId: null,
    featureName: null,
    featureMaxUses: null,
    featureRegainAt: null,
    classEntryId: null,
    className: null,
    action: makeAction({
      id: 900,
      name: "Ember Longsword",
      isAttack: true,
      range: 5,
      attackModifier: 3,
      weaponAttack: true,
      damages: [
        { id: 1, die: "D8", amount: 1, baseDamage: 1, damageType: "SLASHING" },
        { id: 2, die: "D6", amount: 1, baseDamage: null, damageType: "FIRE" },
      ],
      ...action,
    }),
  };
}

// mastery VEX, no THROWN property, no ranged -- a plain melee weapon.
function makeWeapon(overrides: Partial<WeaponStatsDTO> = {}): WeaponStatsDTO {
  const weapon = makeWeaponItem().weapon!;
  return { ...weapon, ...overrides };
}

describe("AttackRow", () => {
  it("renders the name, mastery, range, to-hit and damages", () => {
    render(<AttackRow row={makeRow()} weapon={makeWeapon()} />);

    expect(screen.getByTestId("attack-name")).toHaveTextContent("Ember Longsword");
    expect(screen.getByTestId("attack-mastery")).toHaveTextContent("Vex");
    expect(screen.getByTestId("attack-range")).toHaveTextContent("5 ft");
    expect(screen.getByTestId("attack-tohit")).toHaveTextContent("+3");
    expect(screen.getByTestId("attack-damages")).toHaveTextContent(
      "1d8 + 1 slashing + 1d6 fire",
    );
  });

  it("renders a dash for a weapon with no mastery", () => {
    render(<AttackRow row={makeRow()} weapon={makeWeapon({ mastery: null })} />);

    expect(screen.getByTestId("attack-mastery")).toHaveTextContent("—");
  });

  it("renders a dash when attackModifier is null", () => {
    render(<AttackRow row={makeRow({ attackModifier: null })} weapon={makeWeapon()} />);

    expect(screen.getByTestId("attack-tohit")).toHaveTextContent("—");
  });
});
