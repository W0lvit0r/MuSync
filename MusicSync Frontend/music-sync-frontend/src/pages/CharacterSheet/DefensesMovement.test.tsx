import { describe, it, expect } from "vitest";
import { render, screen, within } from "@testing-library/react";
import DefensesMovement from "./DefensesMovement";
import { buildCharacterDTO } from "@/test/characterSheetFixtures";

describe("DefensesMovement", () => {
  it("shows current/max HP, armor class, and initiative", () => {
    render(
      <DefensesMovement
        character={buildCharacterDTO({
          currentHp: 83,
          maxHp: 83,
          armorClass: 19,
          initiative: -2,
        })}
      />,
    );
    expect(screen.getByText("83 / 83")).toBeInTheDocument();
    expect(screen.getByText("19")).toBeInTheDocument();
    expect(screen.getByText("-2")).toBeInTheDocument();
  });

  it("shows a positive initiative with a '+' sign", () => {
    render(<DefensesMovement character={buildCharacterDTO({ initiative: 4 })} />);
    expect(screen.getByText("+4")).toBeInTheDocument();
  });

  it("shows each defense's type and defendable, formatted from SCREAMING_SNAKE", () => {
    render(
      <DefensesMovement
        character={buildCharacterDTO({
          defenses: [
            { defenseType: "IMMUNITY", defendable: "FRIGHTENED" },
            { defenseType: "RESISTANCE", defendable: "FIRE" },
          ],
        })}
      />,
    );
    const defenses = within(screen.getByTestId("defenses-list"));
    expect(defenses.getByText("Immunity — Frightened")).toBeInTheDocument();
    expect(defenses.getByText("Resistance — Fire")).toBeInTheDocument();
  });

  it("shows 'None' when there are no defenses", () => {
    render(<DefensesMovement character={buildCharacterDTO({ defenses: [] })} />);
    expect(within(screen.getByTestId("defenses-list")).getByText("None")).toBeInTheDocument();
  });

  it("shows only non-zero movement types, formatted as '<Label> <speed>ft.'", () => {
    render(
      <DefensesMovement
        character={buildCharacterDTO({
          walkingSpeed: 45,
          climbingSpeed: 0,
          swimmingSpeed: 70,
          flyingSpeed: 0,
          burrowingSpeed: 0,
        })}
      />,
    );
    const movement = within(screen.getByTestId("movement-list"));
    expect(movement.getByText("Walking 45ft.")).toBeInTheDocument();
    expect(movement.getByText("Swimming 70ft.")).toBeInTheDocument();
    expect(movement.queryByText(/Climbing/)).not.toBeInTheDocument();
    expect(movement.queryByText(/Flying/)).not.toBeInTheDocument();
    expect(movement.queryByText(/Burrowing/)).not.toBeInTheDocument();
  });
});
