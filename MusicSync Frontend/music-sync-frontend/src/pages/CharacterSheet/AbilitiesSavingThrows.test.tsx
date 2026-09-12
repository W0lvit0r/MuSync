import { describe, it, expect } from "vitest";
import { render, screen, within } from "@testing-library/react";
import AbilitiesSavingThrows from "./AbilitiesSavingThrows";
import { CharacterDTO } from "@/types/CharacterSheetTypes";

// Gordon Tumbleweed, the exact example from the backend contract
// (docs/contracts/character-sheet-api.md) -- a real multiclass character
// with a mix of positive, zero, and negative ability/saving-throw modifiers.
function character(overrides: Partial<CharacterDTO> = {}): CharacterDTO {
  return {
    id: 1,
    campaignId: 1,
    ownerId: 5,
    name: "Gordon Tumbleweed",
    species: "Lightfoot Halfling",
    background: "Sailor",
    gender: "Female",
    age: "34",
    size: "SMALL",
    height: "2'10\"",
    weight: "35 lb.",
    alignment: "LAWFUL_NEUTRAL",
    faith: "Yondalla",
    skin: "Tan",
    eyes: "Hazel",
    hair: "Black",
    strength: 15,
    dexterity: 18,
    constitution: 14,
    intelligence: 10,
    wisdom: 12,
    charisma: 8,
    savingThrowStrength: 2,
    savingThrowDexterity: 7,
    savingThrowConstitution: 2,
    savingThrowIntelligence: 0,
    savingThrowWisdom: 1,
    savingThrowCharisma: -1,
    savingThrowStrengthProficient: false,
    savingThrowDexterityProficient: true,
    savingThrowConstitutionProficient: false,
    savingThrowIntelligenceProficient: false,
    savingThrowWisdomProficient: false,
    savingThrowCharismaProficient: false,
    savingThrowModifiers: null,
    proficiencyBonus: 3,
    skills: [],
    classes: [
      { id: 4, classDefinitionId: 4, className: "Cleric", hitDie: "D8", level: 5, spellcasting: [] },
      { id: 5, classDefinitionId: 12, className: "Warlock", hitDie: "D8", level: 5, spellcasting: [] },
    ],
    maxHp: 83,
    currentHp: 83,
    tempHp: 0,
    initiative: -2,
    armorClass: 19,
    defenses: [],
    walkingSpeed: 45,
    climbingSpeed: 0,
    swimmingSpeed: 70,
    flyingSpeed: 0,
    burrowingSpeed: 0,
    darkvision: 60,
    truesight: 0,
    tremorsense: 0,
    passivePerception: 13,
    passiveInsight: 11,
    passiveInvestigation: 10,
    heroicInspiration: false,
    deathSaveSuccesses: 0,
    deathSaveFailures: 0,
    conditions: [],
    strain: 0,
    tenacity: 10,
    armorProficiencies: "Light, Medium",
    weaponProficiencies: "Simple, Martial",
    toolProficiencies: "Thieves' Tools",
    languages: "Common, Elvish",
    copper: 0,
    silver: 0,
    gold: 120,
    electrum: 0,
    platinum: 0,
    carriedWeight: 45,
    encumberedWeight: 150,
    pushWeight: 300,
    items: "",
    attunedItems: "",
    manualReview: false,
    manualReviewReason: null,
    ...overrides,
  };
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
