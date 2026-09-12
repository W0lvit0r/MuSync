import { describe, it, expect } from "vitest";
import { render, screen, within } from "@testing-library/react";
import AbilitiesSavingThrows from "./AbilitiesSavingThrows";
import { buildCharacterDTO } from "@/test/characterSheetFixtures";

// This suite's fixture needs a second (Warlock) class on top of the shared
// Gordon Tumbleweed base to exercise the multiclass line.
function character(overrides: Parameters<typeof buildCharacterDTO>[0] = {}) {
  return buildCharacterDTO({
    classes: [
      { id: 4, classDefinitionId: 4, className: "Cleric", hitDie: "D8", level: 5, spellcasting: [] },
      { id: 5, classDefinitionId: 12, className: "Warlock", hitDie: "D8", level: 5, spellcasting: [] },
    ],
    ...overrides,
  });
}

describe("AbilitiesSavingThrows", () => {
  it("shows the character's name", () => {
    render(<AbilitiesSavingThrows character={character()} />);
    expect(screen.getByText("Gordon Tumbleweed")).toBeInTheDocument();
  });

  it("shows species alongside the multiclass line", () => {
    render(<AbilitiesSavingThrows character={character()} />);
    expect(screen.getByText("Lightfoot Halfling")).toBeInTheDocument();
    expect(screen.getByText("Cleric 5 / Warlock 5")).toBeInTheDocument();
  });

  it("shows each ability's score, modifier, and saving throw modifier", () => {
    render(<AbilitiesSavingThrows character={character()} />);

    const str = within(screen.getByTestId("ability-str"));
    expect(str.getByText("15")).toBeInTheDocument();
    // Strength's ability modifier and saving throw are both +2 here.
    expect(str.getAllByText("+2")).toHaveLength(2);

    const dex = within(screen.getByTestId("ability-dex"));
    expect(dex.getByText("18")).toBeInTheDocument();
    expect(dex.getByText("+4")).toBeInTheDocument();
    expect(dex.getByText("+7")).toBeInTheDocument();

    const con = within(screen.getByTestId("ability-con"));
    expect(con.getByText("14")).toBeInTheDocument();

    const int = within(screen.getByTestId("ability-int"));
    // A zero ability modifier and a zero saving throw both render as "+0".
    expect(int.getAllByText("+0")).toHaveLength(2);

    const wis = within(screen.getByTestId("ability-wis"));
    expect(wis.getByText("12")).toBeInTheDocument();
    // Wisdom's ability modifier and saving throw are both +1 here.
    expect(wis.getAllByText("+1")).toHaveLength(2);

    const cha = within(screen.getByTestId("ability-cha"));
    expect(cha.getByText("8")).toBeInTheDocument();
    // Both charisma's ability modifier and its saving throw are -1.
    expect(cha.getAllByText("-1")).toHaveLength(2);
  });

  it("renders an unmatched (null) class name as 'Unknown' in the header", () => {
    render(
      <AbilitiesSavingThrows
        character={character({
          classes: [
            { id: 1, classDefinitionId: null, className: null, hitDie: null, level: 3, spellcasting: [] },
          ],
        })}
      />,
    );
    expect(screen.getByText("Unknown 3")).toBeInTheDocument();
  });
});
