import { describe, it, expect, vi, beforeEach } from "vitest";
import { renderHook, waitFor, act } from "@testing-library/react";
import { useCharacterSheetData } from "./useCharacterSheetData";
import * as characterSheetService from "@/services/characterSheetService";
import { loadAuthData } from "@/utils/storage";
import { CharacterDTO } from "@/types/CharacterSheetTypes";

vi.mock("@/services/characterSheetService", async (importOriginal) => {
  const actual =
    await importOriginal<typeof import("@/services/characterSheetService")>();
  return {
    ...actual,
    getCharacters: vi.fn(),
    importCharacter: vi.fn(),
  };
});
vi.mock("@/utils/storage");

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
    classes: [],
    maxHp: 83,
    currentHp: 83,
    tempHp: 0,
    initiative: 4,
    armorClass: 16,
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

beforeEach(() => {
  vi.clearAllMocks();
  vi.mocked(loadAuthData).mockResolvedValue({
    id: 5,
    username: "player",
    jwt: "token",
  });
});

describe("useCharacterSheetData", () => {
  it("loads the current user's first character on mount", async () => {
    vi.mocked(characterSheetService.getCharacters).mockResolvedValue([
      character({ id: 1 }),
    ]);
    const { result } = renderHook(() => useCharacterSheetData(7));

    await waitFor(() => expect(result.current.loading).toBe(false));

    expect(characterSheetService.getCharacters).toHaveBeenCalledWith(7, 5);
    expect(result.current.character?.id).toBe(1);
    expect(result.current.error).toBeNull();
  });

  it("sets character to null when the player has none yet", async () => {
    vi.mocked(characterSheetService.getCharacters).mockResolvedValue([]);
    const { result } = renderHook(() => useCharacterSheetData(7));

    await waitFor(() => expect(result.current.loading).toBe(false));

    expect(result.current.character).toBeNull();
  });

  it("sets an error when the fetch fails", async () => {
    vi.mocked(characterSheetService.getCharacters).mockRejectedValue(
      new Error("network down"),
    );
    const { result } = renderHook(() => useCharacterSheetData(7));

    await waitFor(() => expect(result.current.loading).toBe(false));

    expect(result.current.error).toBe("Failed to load character.");
  });

  it("importCharacter sets character from the import response on success", async () => {
    vi.mocked(characterSheetService.getCharacters).mockResolvedValue([]);
    const imported = character({ id: 9, name: "Ivy" });
    vi.mocked(characterSheetService.importCharacter).mockResolvedValue(
      imported,
    );
    const { result } = renderHook(() => useCharacterSheetData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    const file = new File(["fake-bytes"], "ivy.pdf", {
      type: "application/pdf",
    });
    await act(async () => result.current.importCharacter(file));

    expect(characterSheetService.importCharacter).toHaveBeenCalledWith(
      7,
      5,
      file,
    );
    expect(result.current.character?.id).toBe(9);
    expect(result.current.importing).toBe(false);
    expect(result.current.importError).toBeNull();
  });

  it("importCharacter sets importError on failure and leaves character untouched", async () => {
    vi.mocked(characterSheetService.getCharacters).mockResolvedValue([]);
    vi.mocked(characterSheetService.importCharacter).mockRejectedValue({
      isAxiosError: true,
      response: { data: { message: "The PDF couldn't be read." } },
    });
    const { result } = renderHook(() => useCharacterSheetData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    const file = new File(["fake-bytes"], "bad.pdf", {
      type: "application/pdf",
    });
    await act(async () => result.current.importCharacter(file));

    expect(result.current.importError).toBe("The PDF couldn't be read.");
    expect(result.current.character).toBeNull();
    expect(result.current.importing).toBe(false);
  });
});
