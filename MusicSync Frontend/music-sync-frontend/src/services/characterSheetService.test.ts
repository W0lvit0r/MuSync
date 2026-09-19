// src/services/characterSheetService.test.ts
import { describe, it, expect, vi, beforeEach } from "vitest";
import { api } from "@/services/authService";
import {
  getCharacters,
  importCharacter,
  getSkillDefinitions,
  getProficiencyLabels,
  getErrorMessage,
  getCharacterConditions,
  applyCondition,
  unapplyCondition,
  getConditionDefinitions,
} from "./characterSheetService";

vi.mock("@/services/authService", () => ({
  api: {
    get: vi.fn(),
    post: vi.fn(),
    put: vi.fn(),
    delete: vi.fn(),
  },
}));

const mockedApi = vi.mocked(api, true);

beforeEach(() => {
  vi.clearAllMocks();
});

describe("characterSheetService", () => {
  it("getCharacters fetches the campaign's characters for a user", async () => {
    mockedApi.get.mockResolvedValue({ data: [] });
    const result = await getCharacters(7, 5);
    expect(mockedApi.get).toHaveBeenCalledWith("/7/characters", {
      params: { userId: 5 },
    });
    expect(result).toEqual([]);
  });

  it("importCharacter posts multipart form data to the characters URL", async () => {
    const file = new File(["fake-bytes"], "sheet.pdf", {
      type: "application/pdf",
    });
    const character = { id: 1, name: "Gordon Tumbleweed" };
    mockedApi.post.mockResolvedValue({ data: character });

    const result = await importCharacter(7, 5, file);

    expect(mockedApi.post).toHaveBeenCalledTimes(1);
    const [url, formData, config] = mockedApi.post.mock.calls[0];
    expect(url).toBe("/7/characters");
    expect(formData).toBeInstanceOf(FormData);
    expect((formData as FormData).get("file")).toBe(file);
    expect(config).toEqual({
      params: { userId: 5 },
      headers: { "Content-Type": undefined },
    });
    expect(result).toEqual(character);
  });

  it("getErrorMessage extracts the BE message from a 400 response", () => {
    const err = {
      isAxiosError: true,
      response: { data: { message: "The PDF couldn't be read." } },
    };
    expect(getErrorMessage(err, "fallback")).toBe(
      "The PDF couldn't be read.",
    );
  });

  it("getErrorMessage falls back for a non-axios error", () => {
    expect(getErrorMessage(new Error("boom"), "fallback")).toBe("fallback");
  });

  it("getSkillDefinitions fetches the global list with no userId param", async () => {
    const skills = [{ id: 3, name: "Acrobatics", mainAbility: "DEX" }];
    mockedApi.get.mockResolvedValue({ data: skills });
    const result = await getSkillDefinitions();
    expect(mockedApi.get).toHaveBeenCalledWith("/skill-definitions");
    expect(result).toBe(skills);
  });

  // MUSYNC-250/251: also global reference data -- the labels are identical
  // for every character, so no campaignId/userId, same shape as
  // getSkillDefinitions above.
  it("getProficiencyLabels fetches the label maps with no userId param", async () => {
    const labels = {
      armorProficiencies: { HEAVY_ARMOR: "Heavy Armor" },
      weaponProficiencies: { CROSSBOW_LIGHT: "Crossbow, Light" },
      toolProficiencies: { ALCHEMISTS_SUPPLIES: "Alchemist's Supplies" },
      languages: { THIEVES_CANT: "Thieves' Cant" },
    };
    mockedApi.get.mockResolvedValue({ data: labels });
    const result = await getProficiencyLabels();
    expect(mockedApi.get).toHaveBeenCalledWith("/proficiencies/labels");
    expect(result).toBe(labels);
  });

  it("getCharacterConditions fetches the character-scoped projection", async () => {
    mockedApi.get.mockResolvedValue({ data: [] });

    const result = await getCharacterConditions(7, 1, 5);

    expect(mockedApi.get).toHaveBeenCalledWith("/7/characters/1/conditions", {
      params: { userId: 5 },
    });
    expect(result).toEqual([]);
  });

  it("applyCondition PUTs the uppercase constant and returns the full projection", async () => {
    const rows = [{ condition: "PRONE", applied: true, source: "MANUAL" }];
    mockedApi.put.mockResolvedValue({ data: rows });

    const result = await applyCondition(7, 1, 5, "PRONE");

    expect(mockedApi.put).toHaveBeenCalledWith(
      "/7/characters/1/conditions/PRONE",
      null,
      { params: { userId: 5 } },
    );
    expect(result).toEqual(rows);
  });

  it("unapplyCondition DELETEs the condition and returns the full projection", async () => {
    mockedApi.delete.mockResolvedValue({ data: [] });

    const result = await unapplyCondition(7, 1, 5, "PRONE");

    expect(mockedApi.delete).toHaveBeenCalledWith("/7/characters/1/conditions/PRONE", {
      params: { userId: 5 },
    });
    expect(result).toEqual([]);
  });

  it("getConditionDefinitions fetches global reference data with no campaign or user", async () => {
    mockedApi.get.mockResolvedValue({ data: [] });

    await getConditionDefinitions();

    expect(mockedApi.get).toHaveBeenCalledWith("/conditions");
  });
});
