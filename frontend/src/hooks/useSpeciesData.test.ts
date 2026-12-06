import { describe, it, expect, vi, beforeEach } from "vitest";
import { renderHook, waitFor, act } from "@testing-library/react";
import { AxiosError, type InternalAxiosRequestConfig } from "axios";
import { useSpeciesData } from "./useSpeciesData";
import * as speciesService from "@/services/speciesService";
import * as featureTreeService from "@/services/featureTreeService";
import * as characterSheetService from "@/services/characterSheetService";
import * as spellsService from "@/services/spellsService";
import * as classesService from "@/services/classesService";
import { loadAuthData } from "@/utils/storage";
import { SpeciesDTO } from "@/types/SpeciesTypes";

vi.mock("@/services/speciesService");
vi.mock("@/services/featureTreeService", async (importOriginal) => {
  const actual = await importOriginal<typeof import("@/services/featureTreeService")>();
  return { ...actual, treeCreateFeature: vi.fn() };
});
vi.mock("@/utils/storage");
vi.mock("@/services/characterSheetService", () => ({ getSkillDefinitions: vi.fn() }));
vi.mock("@/services/spellsService", () => ({ getSpells: vi.fn() }));
vi.mock("@/services/classesService", async (importOriginal) => {
  const actual = await importOriginal<typeof import("@/services/classesService")>();
  return { ...actual, getClasses: vi.fn() };
});

function species(overrides: Partial<SpeciesDTO>): SpeciesDTO {
  return {
    id: 1,
    campaignId: 7,
    parentId: null,
    name: "Halfling (Nox)",
    description: null,
    sizes: ["SMALL"],
    creatureType: "HUMANOID",
    spellcastingAbilities: [],
    leaf: true,
    features: [],
    subspecies: [],
    ...overrides,
  };
}

beforeEach(() => {
  vi.clearAllMocks();
  vi.mocked(loadAuthData).mockResolvedValue({ id: 5, username: "dm", jwt: "token" });
  vi.mocked(characterSheetService.getSkillDefinitions).mockResolvedValue([]);
  vi.mocked(spellsService.getSpells).mockResolvedValue([]);
  vi.mocked(classesService.getClasses).mockResolvedValue([]);
});

describe("useSpeciesData", () => {
  it("exposesTheCampaignClassesForSpellChoices", async () => {
    vi.mocked(speciesService.getSpeciesTree).mockResolvedValue([]);
    vi.mocked(classesService.getClasses).mockResolvedValue([
      { id: 4, name: "Wizard", campaignId: null } as never,
      { id: 9, name: "Tinker", campaignId: 7 } as never,
    ]);

    const { result } = renderHook(() => useSpeciesData(7));

    await waitFor(() => expect(result.current.spellClasses).toHaveLength(2));
    expect(classesService.getClasses).toHaveBeenCalledWith(7, 5);
    expect(result.current.spellClasses).toEqual([{ id: 4, name: "Wizard" }, { id: 9, name: "Tinker" }]);
    expect(result.current.referenceError).toBeNull();
  });

  it("a failing class list is not a reference error", async () => {
    vi.mocked(speciesService.getSpeciesTree).mockResolvedValue([]);
    vi.mocked(classesService.getClasses).mockRejectedValue(new Error("boom"));

    const { result } = renderHook(() => useSpeciesData(7));

    await waitFor(() => expect(result.current.loading).toBe(false));
    await waitFor(() => expect(classesService.getClasses).toHaveBeenCalled());
    expect(result.current.spellClasses).toEqual([]);
    expect(result.current.referenceError).toBeNull();
  });

  it("loads the tree as the DM", async () => {
    vi.mocked(speciesService.getSpeciesTree).mockResolvedValue([species({})]);

    const { result } = renderHook(() => useSpeciesData(7));

    await waitFor(() => expect(result.current.loading).toBe(false));
    expect(speciesService.getSpeciesTree).toHaveBeenCalledWith(7, 5);
    expect(result.current.species.map((s) => s.name)).toEqual(["Halfling (Nox)"]);
  });

  it("a feature mutation replaces the species inside its parent", async () => {
    const child = species({ id: 2, parentId: 1, name: "Lightfoot (Nox)" });
    vi.mocked(speciesService.getSpeciesTree).mockResolvedValue([
      species({ leaf: false, subspecies: [child] }),
    ]);
    const updated = { ...child, features: [{ id: 30, name: "Lucky" } as SpeciesDTO["features"][number]] };
    vi.mocked(featureTreeService.treeCreateFeature).mockResolvedValue(updated);

    const { result } = renderHook(() => useSpeciesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await act(() => result.current.treeApiFor(2).createFeature({ kind: "GRANTED", name: "Lucky", level: 1 } as never));

    expect(featureTreeService.treeCreateFeature).toHaveBeenCalledWith(7, 5, { kind: "species", id: 2 }, expect.anything());
    expect(result.current.species[0].subspecies[0].features.map((f) => f.name)).toEqual(["Lucky"]);
  });

  it("create rejects when the server refuses", async () => {
    vi.mocked(speciesService.getSpeciesTree).mockResolvedValue([]);
    const config = {} as InternalAxiosRequestConfig;
    const axiosError = new AxiosError(
      "Request failed with status code 409",
      "ERR_BAD_REQUEST",
      config,
      undefined,
      { data: { message: "Elf is an SRD species" }, status: 409, statusText: "Conflict", headers: {}, config },
    );
    vi.mocked(speciesService.createSpecies).mockRejectedValue(axiosError);

    const { result } = renderHook(() => useSpeciesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await expect(
      result.current.createSpecies({
        name: "Elf", parentId: null, description: null, sizes: [], creatureType: null, spellcastingAbilities: [],
      }),
    ).rejects.toThrow("Elf is an SRD species");
  });
});
