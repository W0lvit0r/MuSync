import { describe, it, expect, vi, beforeEach } from "vitest";
import { act, renderHook, waitFor } from "@testing-library/react";
import { useSpellLists } from "./useSpellLists";
import * as spellsService from "@/services/spellsService";
import * as classesService from "@/services/classesService";
import { loadAuthData } from "@/utils/storage";
import { SpellListDTO } from "@/types/SpellsTypes";

vi.mock("@/services/spellsService");
vi.mock("@/services/classesService", async (importOriginal) => {
  const actual = await importOriginal<typeof import("@/services/classesService")>();
  return { ...actual, getClasses: vi.fn() };
});
vi.mock("@/utils/storage");

const getSpellLists = vi.mocked(spellsService.getSpellLists);

function list(overrides: Partial<SpellListDTO> = {}): SpellListDTO {
  return {
    id: 1,
    campaignId: 7,
    name: "Wizard List",
    classes: [],
    spells: [],
    ...overrides,
  };
}

function conflict(message: string) {
  return { isAxiosError: true, response: { data: { message } } };
}

async function renderLoaded() {
  const hook = renderHook(() => useSpellLists(7));
  await waitFor(() => expect(hook.result.current.loading).toBe(false));
  return hook;
}

beforeEach(() => {
  vi.clearAllMocks();
  vi.mocked(loadAuthData).mockResolvedValue({ id: 5, username: "dm", jwt: "token" });
  getSpellLists.mockResolvedValue([list()]);
  vi.mocked(classesService.getClasses).mockResolvedValue([
    {
      id: 3,
      campaignId: null,
      name: "Wizard",
      casterProgression: "FULL",
      hitDie: "D6",
      mainAbilities: ["INT"],
      savingThrowProficiencies: [],
      spellcastingAbility: null,
      replacesClassId: null,
      budgets: [],
      features: [],
    },
    {
      id: 12,
      campaignId: 7,
      name: "Runeblade",
      casterProgression: null,
      hitDie: null,
      mainAbilities: [],
      savingThrowProficiencies: [],
      spellcastingAbility: null,
      replacesClassId: null,
      budgets: [],
      features: [],
    },
  ]);
});

describe("useSpellLists", () => {
  it("loads the lists and the campaign's class options, global and homebrew", async () => {
    const { result } = await renderLoaded();

    expect(getSpellLists).toHaveBeenCalledWith(7, 5);
    expect(classesService.getClasses).toHaveBeenCalledWith(7, 5);
    expect(result.current.lists).toHaveLength(1);
    expect(result.current.classOptions).toEqual([
      { id: 3, name: "Wizard", global: true },
      { id: 12, name: "Runeblade", global: false },
    ]);
    expect(result.current.selectedList).toBeNull();
  });

  it("exposes an error when loading fails", async () => {
    getSpellLists.mockRejectedValue(new Error("boom"));
    const { result } = await renderLoaded();

    expect(result.current.error).toBe("Failed to load spell lists.");
  });

  it("selectList selects a list by id", async () => {
    const { result } = await renderLoaded();

    act(() => {
      result.current.selectList(1);
    });

    expect(result.current.selectedList?.name).toBe("Wizard List");
  });

  it("createList creates, reloads and selects the new list", async () => {
    vi.mocked(spellsService.createSpellList).mockResolvedValue(list({ id: 2, name: "Cleric List" }));
    const { result } = await renderLoaded();
    getSpellLists.mockResolvedValue([list(), list({ id: 2, name: "Cleric List" })]);

    await act(async () => {
      await result.current.createList("Cleric List");
    });

    expect(spellsService.createSpellList).toHaveBeenCalledWith(7, 5, "Cleric List");
    expect(result.current.lists).toHaveLength(2);
    expect(result.current.selectedList?.name).toBe("Cleric List");
  });

  it("createList rethrows the backend message", async () => {
    vi.mocked(spellsService.createSpellList).mockRejectedValue(
      conflict("a spell list named 'Wizard List' already exists in this campaign"),
    );
    const { result } = await renderLoaded();

    await expect(result.current.createList("Wizard List")).rejects.toThrow(
      "a spell list named 'Wizard List' already exists in this campaign",
    );
  });

  it("renameList renames and reloads", async () => {
    vi.mocked(spellsService.renameSpellList).mockResolvedValue(list({ name: "Arcane List" }));
    const { result } = await renderLoaded();
    getSpellLists.mockResolvedValue([list({ name: "Arcane List" })]);

    await act(async () => {
      await result.current.renameList(1, "Arcane List");
    });

    expect(spellsService.renameSpellList).toHaveBeenCalledWith(7, 5, 1, "Arcane List");
    expect(result.current.lists[0].name).toBe("Arcane List");
  });

  it("deleteList deletes, reloads and clears the selection", async () => {
    vi.mocked(spellsService.deleteSpellList).mockResolvedValue();
    const { result } = await renderLoaded();
    act(() => {
      result.current.selectList(1);
    });
    getSpellLists.mockResolvedValue([]);

    await act(async () => {
      await result.current.deleteList(1);
    });

    expect(spellsService.deleteSpellList).toHaveBeenCalledWith(7, 5, 1);
    expect(result.current.lists).toEqual([]);
    expect(result.current.selectedListId).toBeNull();
  });

  it("saveListContents only sends the parts it is given, then reloads", async () => {
    vi.mocked(spellsService.setSpellListSpells).mockResolvedValue(list());
    const { result } = await renderLoaded();
    getSpellLists.mockClear();

    await act(async () => {
      await result.current.saveListContents(1, null, [42, 43]);
    });

    expect(spellsService.setSpellListClasses).not.toHaveBeenCalled();
    expect(spellsService.setSpellListSpells).toHaveBeenCalledWith(7, 5, 1, [42, 43]);
    expect(getSpellLists).toHaveBeenCalledTimes(1);
  });

  it("saveListContents sends classes then spells", async () => {
    vi.mocked(spellsService.setSpellListClasses).mockResolvedValue(list());
    vi.mocked(spellsService.setSpellListSpells).mockResolvedValue(list());
    const { result } = await renderLoaded();

    await act(async () => {
      await result.current.saveListContents(1, { classIds: [3, 12] }, [42]);
    });

    expect(spellsService.setSpellListClasses).toHaveBeenCalledWith(7, 5, 1, [3, 12]);
    expect(spellsService.setSpellListSpells).toHaveBeenCalledWith(7, 5, 1, [42]);
  });

  it("saveListContents reloads even when a PUT fails and rethrows its message", async () => {
    vi.mocked(spellsService.setSpellListClasses).mockResolvedValue(list());
    vi.mocked(spellsService.setSpellListSpells).mockRejectedValue(conflict("one or more ids are null"));
    const { result } = await renderLoaded();
    getSpellLists.mockClear();

    await expect(
      result.current.saveListContents(1, { classIds: [12] }, [42]),
    ).rejects.toThrow("one or more ids are null");
    expect(getSpellLists).toHaveBeenCalledTimes(1);
  });
});
