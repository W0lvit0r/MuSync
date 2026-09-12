// src/pages/CharacterSheet/CharacterSheetView.test.tsx
import { describe, it, expect, vi } from "vitest";
import { render, screen, fireEvent } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import CharacterSheetView from "./CharacterSheetView";
import * as useCharacterSheetDataModule from "@/hooks/useCharacterSheetData";
import { CharacterDTO } from "@/types/CharacterSheetTypes";

vi.mock("@/hooks/useCharacterSheetData");

function character(overrides: Partial<CharacterDTO> = {}): CharacterDTO {
  return {
    id: 1,
    campaignId: 7,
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

function renderAt(path: string) {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <Routes>
        <Route
          path="/charactersheet/:campaignId/:isOwner"
          element={<CharacterSheetView />}
        />
        <Route
          path="/homepage/:campaignId/:isOwner"
          element={<div>Homepage</div>}
        />
      </Routes>
    </MemoryRouter>,
  );
}

function mockHook(
  overrides: Partial<
    ReturnType<typeof useCharacterSheetDataModule.useCharacterSheetData>
  >,
) {
  vi.mocked(useCharacterSheetDataModule.useCharacterSheetData).mockReturnValue(
    {
      character: null,
      loading: false,
      error: null,
      importing: false,
      importError: null,
      importCharacter: vi.fn(),
      ...overrides,
    },
  );
}

describe("CharacterSheetView", () => {
  it("shows a loading state", () => {
    mockHook({ loading: true });
    renderAt("/charactersheet/7/1");
    expect(screen.getByText("Loading...")).toBeInTheDocument();
  });

  it("shows an error state", () => {
    mockHook({ error: "Failed to load character." });
    renderAt("/charactersheet/7/1");
    expect(screen.getByText("Failed to load character.")).toBeInTheDocument();
  });

  it("shows the import panel when there is no character yet", () => {
    mockHook({ character: null });
    renderAt("/charactersheet/7/1");
    expect(
      screen.getByText(/Import a D&D Beyond PDF export/i),
    ).toBeInTheDocument();
  });

  it("shows the loaded character's name, species, and class line", () => {
    mockHook({ character: character() });
    renderAt("/charactersheet/7/1");
    expect(screen.getByText("Gordon Tumbleweed")).toBeInTheDocument();
    expect(screen.getByText("Lightfoot Halfling")).toBeInTheDocument();
    expect(screen.getByText("Cleric 5")).toBeInTheDocument();
  });

  it("navigates back to the homepage", () => {
    mockHook({ character: null });
    renderAt("/charactersheet/7/1");
    fireEvent.click(screen.getByRole("button", { name: "Back" }));
    expect(screen.getByText("Homepage")).toBeInTheDocument();
  });
});
