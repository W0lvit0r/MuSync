import { describe, it, expect, vi, beforeEach } from "vitest";
import { api } from "@/services/authService";
import {
  createSpell,
  createSpellList,
  deleteSpellList,
  getSpellLists,
  getSpells,
  renameSpellList,
  searchSpells,
  setSpellListClasses,
  setSpellListSpells,
  updateSpell,
} from "./spellsService";
import { SpellRequestDTO } from "@/types/SpellsTypes";

vi.mock("@/services/authService", () => ({
  api: {
    get: vi.fn(),
    post: vi.fn(),
    put: vi.fn(),
    delete: vi.fn(),
  },
}));

const mockedApi = vi.mocked(api, true);

const request = { name: "Zap" } as SpellRequestDTO;

beforeEach(() => {
  vi.clearAllMocks();
});

describe("spellsService", () => {
  it("searchSpells sends paging and only the filters that are set", async () => {
    const page = { content: [], page: 0, size: 20, totalElements: 0, totalPages: 0 };
    mockedApi.get.mockResolvedValue({ data: page });

    const result = await searchSpells(7, 5, { name: "  ", level: null, school: null }, 0);

    expect(mockedApi.get).toHaveBeenCalledWith("/7/spells", {
      params: { userId: 5, page: 0, size: 20 },
    });
    expect(result).toBe(page);
  });

  it("searchSpells sends trimmed name, level 0 and school", async () => {
    mockedApi.get.mockResolvedValue({
      data: { content: [], page: 2, size: 10, totalElements: 0, totalPages: 0 },
    });

    await searchSpells(7, 5, { name: " fire ", level: 0, school: "EVOCATION" }, 2, 10);

    expect(mockedApi.get).toHaveBeenCalledWith("/7/spells", {
      params: { userId: 5, page: 2, size: 10, name: "fire", level: 0, school: "EVOCATION" },
    });
  });

  it("searchSpells throws when the response isn't a page (backend/contract mismatch)", async () => {
    mockedApi.get.mockResolvedValue({ data: [] });

    await expect(searchSpells(7, 5, { name: "", level: null, school: null }, 0)).rejects.toThrow(
      "Unexpected response from the spell search.",
    );
  });

  it("getSpells fetches every global + campaign homebrew spell from the unpaged summary", async () => {
    const spells = [{ id: 42, campaignId: null, name: "Fireball", level: 3 }];
    mockedApi.get.mockResolvedValue({ data: spells });
    const result = await getSpells(7, 5);
    expect(mockedApi.get).toHaveBeenCalledWith("/7/spells/summary", {
      params: { userId: 5 },
    });
    expect(result).toBe(spells);
  });

  it("createSpell posts the request", async () => {
    mockedApi.post.mockResolvedValue({ data: { id: 1 } });
    const result = await createSpell(7, 5, request);
    expect(mockedApi.post).toHaveBeenCalledWith("/7/spells", request, { params: { userId: 5 } });
    expect(result).toEqual({ id: 1 });
  });

  it("updateSpell puts the request", async () => {
    mockedApi.put.mockResolvedValue({ data: { id: 3 } });
    const result = await updateSpell(7, 5, 3, request);
    expect(mockedApi.put).toHaveBeenCalledWith("/7/spells/3", request, { params: { userId: 5 } });
    expect(result).toEqual({ id: 3 });
  });

  it("getSpellLists fetches the campaign's lists", async () => {
    mockedApi.get.mockResolvedValue({ data: [] });
    const result = await getSpellLists(7, 5);
    expect(mockedApi.get).toHaveBeenCalledWith("/7/spelllists", { params: { userId: 5 } });
    expect(result).toEqual([]);
  });

  it("createSpellList and renameSpellList send the name", async () => {
    mockedApi.post.mockResolvedValue({ data: { id: 1 } });
    mockedApi.put.mockResolvedValue({ data: { id: 1 } });

    await createSpellList(7, 5, "Wizard List");
    await renameSpellList(7, 5, 1, "Arcane List");

    expect(mockedApi.post).toHaveBeenCalledWith(
      "/7/spelllists",
      { name: "Wizard List" },
      { params: { userId: 5 } },
    );
    expect(mockedApi.put).toHaveBeenCalledWith(
      "/7/spelllists/1",
      { name: "Arcane List" },
      { params: { userId: 5 } },
    );
  });

  it("deleteSpellList deletes the list", async () => {
    mockedApi.delete.mockResolvedValue({ data: "" });
    await deleteSpellList(7, 5, 1);
    expect(mockedApi.delete).toHaveBeenCalledWith("/7/spelllists/1", { params: { userId: 5 } });
  });

  it("setSpellListClasses and setSpellListSpells replace the sets", async () => {
    mockedApi.put.mockResolvedValue({ data: { id: 1 } });

    await setSpellListClasses(7, 5, 1, [3, 12]);
    await setSpellListSpells(7, 5, 1, [42]);

    expect(mockedApi.put).toHaveBeenCalledWith(
      "/7/spelllists/1/classes",
      { classIds: [3, 12] },
      { params: { userId: 5 } },
    );
    expect(mockedApi.put).toHaveBeenCalledWith(
      "/7/spelllists/1/spells",
      { spellIds: [42] },
      { params: { userId: 5 } },
    );
  });

  // Pins the real caller's key set: the backend rejects the pre-merge
  // globalClassIds/homebrewClassIds body with a 400 ("This app version is
  // out of date"), so the request body must carry classIds and nothing else.
  it("setSpellListClasses sends only classIds, never the old globalClassIds/homebrewClassIds keys", async () => {
    mockedApi.put.mockResolvedValue({ data: { id: 1 } });

    await setSpellListClasses(7, 99, 4, [3, 12]);

    const body = mockedApi.put.mock.calls[0][1] as Record<string, unknown>;
    expect(Object.keys(body)).toEqual(["classIds"]);
    expect(mockedApi.put).toHaveBeenCalledWith(
      "/7/spelllists/4/classes",
      { classIds: [3, 12] },
      { params: { userId: 99 } },
    );
  });
});
