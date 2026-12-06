import { describe, it, expect, vi, beforeEach } from "vitest";
import { api } from "@/services/authService";
import {
  assignSpecies,
  createSpecies,
  deleteSpecies,
  getSpeciesEntries,
  getSpeciesTree,
  updateSpecies,
} from "./speciesService";

vi.mock("@/services/authService", () => ({
  api: { get: vi.fn(), post: vi.fn(), put: vi.fn(), delete: vi.fn() },
}));

const mockedApi = vi.mocked(api, true);

beforeEach(() => {
  vi.clearAllMocks();
});

const REQUEST = {
  name: "Lightfoot",
  parentId: 4,
  description: null,
  sizes: null,
  creatureType: null,
  spellcastingAbilities: null,
};

describe("speciesService", () => {
  it("reads the tree and the entries as the DM", async () => {
    mockedApi.get.mockResolvedValue({ data: [] });
    await getSpeciesTree(7, 5);
    await getSpeciesEntries(7, 5);
    expect(mockedApi.get).toHaveBeenCalledWith("/7/species", { params: { userId: 5 } });
    expect(mockedApi.get).toHaveBeenCalledWith("/7/species-entries", { params: { userId: 5 } });
  });

  it("creates, updates and deletes a species", async () => {
    mockedApi.post.mockResolvedValue({ data: { id: 1 } });
    mockedApi.put.mockResolvedValue({ data: { id: 1 } });
    mockedApi.delete.mockResolvedValue({ data: undefined });
    await createSpecies(7, 5, REQUEST);
    await updateSpecies(7, 5, 1, { ...REQUEST, sizes: [], spellcastingAbilities: [] });
    await deleteSpecies(7, 5, 1);
    expect(mockedApi.post).toHaveBeenCalledWith("/7/species", REQUEST, { params: { userId: 5 } });
    expect(mockedApi.put).toHaveBeenCalledWith(
      "/7/species/1",
      { ...REQUEST, sizes: [], spellcastingAbilities: [] },
      { params: { userId: 5 } },
    );
    expect(mockedApi.delete).toHaveBeenCalledWith("/7/species/1", { params: { userId: 5 } });
  });

  it("assigns and unlinks a character's species", async () => {
    mockedApi.put.mockResolvedValue({ data: {} });
    await assignSpecies(7, 5, 3, 4);
    await assignSpecies(7, 5, 3, null);
    expect(mockedApi.put).toHaveBeenCalledWith("/7/species-entries/3", { speciesId: 4 }, { params: { userId: 5 } });
    expect(mockedApi.put).toHaveBeenCalledWith("/7/species-entries/3", { speciesId: null }, { params: { userId: 5 } });
  });
});
