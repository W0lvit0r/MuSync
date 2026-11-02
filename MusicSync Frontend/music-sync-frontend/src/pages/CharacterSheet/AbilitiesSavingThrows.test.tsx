import { describe, it, expect } from "vitest";
import { render, screen, within } from "@testing-library/react";
import AbilitiesSavingThrows from "./AbilitiesSavingThrows";
import { buildCharacterDTO, modified } from "@/test/characterSheetFixtures";

// This suite's fixture needs a second (Warlock) class on top of the shared
// Gordon Tumbleweed base to exercise the multiclass line.
function character(overrides: Parameters<typeof buildCharacterDTO>[0] = {}) {
  return buildCharacterDTO({
    classes: [
      { id: 4, classId: 4, className: "Cleric", hitDie: "D8", level: 5, firstClass: false, spellcasting: [] },
      { id: 5, classId: 12, className: "Warlock", hitDie: "D8", level: 5, firstClass: false, spellcasting: [] },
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

  it("showsTheBackgroundBesideSpeciesAndClasses", () => {
    render(<AbilitiesSavingThrows character={character({ background: "  Sailor " })} />);
    const line = screen.getByText("Lightfoot Halfling").parentElement!;
    expect(within(line).getByText("Sailor")).toBeInTheDocument();
    expect(line.textContent).toBe("Lightfoot HalflingCleric 5 / Warlock 5Sailor");
  });

  it.each([[""], ["   "], [null]])("blankBackgroundShowsNothing (%j)", (blank) => {
    render(<AbilitiesSavingThrows character={character({ background: blank as unknown as string })} />);
    const line = screen.getByText("Lightfoot Halfling").parentElement!;
    // Species and classes only: no third span and so no stray gap.
    expect(line.children).toHaveLength(2);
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
            { id: 1, classId: null, className: null, hitDie: null, level: 3, firstClass: false, spellcasting: [] },
          ],
        })}
      />,
    );
    expect(screen.getByText("Unknown 3")).toBeInTheDocument();
  });

  // The backend calculates savingThrow<Ability> with the proficiency bonus and
  // Modifications already folded in. Adding proficiencyBonus here again would
  // double-count it -- this pins the displayed number to exactly what the API
  // sent, which is the whole point of the calculated-values shape.
  it("shows a proficient saving throw exactly as calculated, without re-adding the proficiency bonus", () => {
    render(
      <AbilitiesSavingThrows
        character={character({
          dexterity: modified(18),
          savingThrowDexterity: modified(7),
          savingThrowDexterityProficient: true,
          proficiencyBonus: modified(3),
        })}
      />,
    );
    const dex = within(screen.getByTestId("ability-dex"));
    expect(dex.getByText("+7")).toBeInTheDocument();
    expect(dex.queryByText("+10")).not.toBeInTheDocument();
  });

  it("shows a saving throw improved by a Modification at its calculated total", () => {
    render(
      <AbilitiesSavingThrows
        character={character({
          savingThrowWisdom: modified(4, [
            { type: "BONUS", origin: "PASSIVE", value: 3, label: "Bless" },
          ]),
        })}
      />,
    );
    expect(within(screen.getByTestId("ability-wis")).getByText("+4")).toBeInTheDocument();
  });

  it("shows a placeholder for an ability that was never imported", () => {
    render(
      <AbilitiesSavingThrows
        character={character({ strength: null, savingThrowStrength: null })}
      />,
    );
    expect(within(screen.getByTestId("ability-str")).getAllByText("—")).toHaveLength(3);
  });

  it("shows a breakdown title on the saving throw when there is a PASSIVE modification", () => {
    render(
      <AbilitiesSavingThrows
        character={character({
          savingThrowWisdom: modified(4, [
            { type: "BONUS", origin: "PASSIVE", value: 3, label: "Bless" },
          ]),
        })}
      />,
    );
    const savingThrowDiv = screen.getByTestId("saving-throw-wis");
    expect(savingThrowDiv).toHaveAttribute("title", "+3 Bless");
  });
});
