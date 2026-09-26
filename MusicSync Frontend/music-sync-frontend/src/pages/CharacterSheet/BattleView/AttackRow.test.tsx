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

  it("renders the versatile line for a weapon with versatile damage", () => {
    // makeWeaponItem's weapon carries versatileDie D10 / versatileAmount 1.
    render(<AttackRow row={makeRow()} weapon={makeWeapon()} />);

    expect(screen.getByTestId("attack-versatile")).toHaveTextContent("Versatile 1d10");
  });

  it("renders no versatile line for a non-versatile weapon", () => {
    render(
      <AttackRow
        row={makeRow()}
        weapon={makeWeapon({ versatileDie: null, versatileAmount: null })}
      />,
    );

    expect(screen.queryByTestId("attack-versatile")).not.toBeInTheDocument();
  });

  it("renders dashes and no versatile line when the entry's weapon can't be resolved", () => {
    render(<AttackRow row={makeRow()} weapon={null} />);

    expect(screen.getByTestId("attack-mastery")).toHaveTextContent("—");
    expect(screen.getByTestId("attack-range")).toHaveTextContent("5 ft");
    expect(screen.queryByTestId("attack-versatile")).not.toBeInTheDocument();
  });

  // Fix round 2: a thrown weapon's range ("5 ft · thrown 20/60 ft") wrapped
  // to two lines at the column's fixed width, growing that row taller than
  // its neighbours. It should truncate to one line, with the full value
  // still reachable via the title tooltip -- same treatment as other
  // fixed-width columns in this codebase (e.g. NoteTreeNode's title).
  it("truncates a long thrown-weapon range to one line but keeps the full text in a title attribute", () => {
    render(
      <AttackRow
        row={makeRow()}
        weapon={makeWeapon({ properties: ["THROWN"], normalRange: 20, longRange: 60 })}
      />,
    );

    const rangeCell = screen.getByTestId("attack-range");
    expect(rangeCell).toHaveClass("truncate");
    expect(rangeCell).toHaveAttribute("title", rangeCell.textContent ?? "");
  });

  // E2 sheet-parity Task 9: levelBasis threads through to formatDamages so a
  // scaling row (e.g. a class feature that grows a weapon's damage) resolves
  // against the right level.
  describe("levelBasis (Task 9)", () => {
    it("resolves a scaling row against the given levelBasis", () => {
      const row = makeRow({
        damages: [
          {
            id: 1,
            die: "D6",
            amount: 1,
            baseDamage: null,
            damageType: "FIRE",
            scalingRows: [
              { classLevel: 1, amount: 1, die: null, flatDamage: null },
              { classLevel: 5, amount: 3, die: null, flatDamage: null },
            ],
          },
        ],
      });
      render(<AttackRow row={row} weapon={makeWeapon()} levelBasis={5} />);

      expect(screen.getByTestId("attack-damages")).toHaveTextContent("3d6 fire");
    });

    it("renders the unscaled base when levelBasis is omitted", () => {
      const row = makeRow({
        damages: [
          {
            id: 1,
            die: "D6",
            amount: 1,
            baseDamage: null,
            damageType: "FIRE",
            scalingRows: [{ classLevel: 5, amount: 3, die: null, flatDamage: null }],
          },
        ],
      });
      render(<AttackRow row={row} weapon={makeWeapon()} />);

      expect(screen.getByTestId("attack-damages")).toHaveTextContent("1d6 fire");
    });
  });
});
