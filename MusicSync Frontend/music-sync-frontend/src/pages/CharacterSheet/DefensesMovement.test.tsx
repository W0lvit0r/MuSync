import { describe, it, expect } from "vitest";
import { render, screen, within } from "@testing-library/react";
import DefensesMovement from "./DefensesMovement";
import { buildCharacterDTO, modified } from "@/test/characterSheetFixtures";

describe("DefensesMovement", () => {
  it("shows current/max HP, armor class, and initiative", () => {
    render(
      <DefensesMovement
        character={buildCharacterDTO({
          currentHp: 83,
          maxHp: modified(83),
          armorClass: modified(19),
          initiative: modified(-2),
        })}
      />,
    );
    expect(screen.getByText("83 / 83")).toBeInTheDocument();
    expect(screen.getByText("19")).toBeInTheDocument();
    expect(screen.getByText("-2")).toBeInTheDocument();
  });

  it("shows HP from the derived max HP", () => {
    render(<DefensesMovement character={buildCharacterDTO({ currentHp: 20, maxHp: modified(28) })} />);
    expect(screen.getByText("20 / 28")).toBeInTheDocument();
  });

  it("shows a placeholder when max HP can't be derived", () => {
    render(<DefensesMovement character={buildCharacterDTO({ currentHp: 5, maxHp: null })} />);
    expect(screen.getByText("5 / —")).toBeInTheDocument();
  });

  it("shows a positive initiative with a '+' sign", () => {
    render(<DefensesMovement character={buildCharacterDTO({ initiative: modified(4) })} />);
    expect(screen.getByText("+4")).toBeInTheDocument();
  });

  it("shows a placeholder for an armor class that was never imported", () => {
    render(<DefensesMovement character={buildCharacterDTO({ armorClass: null })} />);
    expect(screen.getByText("—")).toBeInTheDocument();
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

  // speeds[] is sparse: an absent type isn't a zero to filter out, it simply
  // isn't in the list, so everything returned gets rendered.
  it("shows every speed in the sparse list, formatted as '<Label> <speed>ft.'", () => {
    render(
      <DefensesMovement
        character={buildCharacterDTO({
          speeds: [
            { type: "WALKING", value: 45, modifications: [] },
            { type: "SWIMMING", value: 70, modifications: [] },
          ],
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

  it("lists speeds in walking/climbing/swimming/flying/burrowing order, whatever order they arrive in", () => {
    render(
      <DefensesMovement
        character={buildCharacterDTO({
          speeds: [
            { type: "FLYING", value: 30, modifications: [] },
            { type: "WALKING", value: 45, modifications: [] },
            { type: "CLIMBING", value: 10, modifications: [] },
          ],
        })}
      />,
    );
    const rendered = within(screen.getByTestId("movement-list"))
      .getAllByTestId(/^movement-/)
      .map((node) => node.textContent);
    expect(rendered).toEqual(["Walking 45ft.", "Climbing 10ft.", "Flying 30ft."]);
  });

  it("shows 'None' when the character has no speeds at all", () => {
    render(<DefensesMovement character={buildCharacterDTO({ speeds: [] })} />);
    expect(within(screen.getByTestId("movement-list")).getByText("None")).toBeInTheDocument();
  });

  it("shows a breakdown title on the AC stat block when there are modifications", () => {
    const { container } = render(
      <DefensesMovement
        character={buildCharacterDTO({
          armorClass: modified(19, [
            { type: "SET_BASE", origin: "PASSIVE", value: 10, label: "Plate" },
            { type: "BONUS", origin: "PASSIVE", value: 2, label: "Shield" },
          ]),
        })}
      />,
    );
    // Find the AC stat block div and check its title attribute
    const acStatBlock = Array.from(container.querySelectorAll('div[class*="rounded"]')).find(
      (el) =>
        el.textContent &&
        el.textContent.includes("19") &&
        el.textContent.includes("AC"),
    );
    expect(acStatBlock).toHaveAttribute(
      "title",
      "= 10 Plate (base)\n+2 Shield",
    );
  });
});
