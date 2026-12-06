import { describe, it, expect, vi, beforeEach } from "vitest";
import { renderHook, waitFor, act } from "@testing-library/react";
import { useSubclassesData } from "./useSubclassesData";
import * as subclassesService from "@/services/subclassesService";
import * as characterSheetService from "@/services/characterSheetService";
import * as spellsService from "@/services/spellsService";
import * as classesService from "@/services/classesService";
import { loadAuthData } from "@/utils/storage";
import { SubclassDTO, SubclassGroupDTO } from "@/types/ClassesTypes";

vi.mock("@/services/subclassesService", async (importOriginal) => {
  const actual =
    await importOriginal<typeof import("@/services/subclassesService")>();
  return {
    ...actual,
    getSubclassGroups: vi.fn(),
    getSubclass: vi.fn(),
    createSubclass: vi.fn(),
    renameSubclass: vi.fn(),
    deleteSubclass: vi.fn(),
    clearSubclassCasterProgression: vi.fn(),
    setSubclassSpellcastingAbility: vi.fn(),
    setSubclassSpellList: vi.fn(),
    setSubclassBudgets: vi.fn(),
    createSubclassFeature: vi.fn(),
  };
});
vi.mock("@/utils/storage");
vi.mock("@/services/characterSheetService", () => ({
  getSkillDefinitions: vi.fn(),
}));
vi.mock("@/services/spellsService", () => ({
  getSpells: vi.fn(),
}));
vi.mock("@/services/classesService", async (importOriginal) => {
  const actual = await importOriginal<typeof import("@/services/classesService")>();
  return { ...actual, getClasses: vi.fn() };
});

function sub(overrides: Partial<SubclassDTO>): SubclassDTO {
  return {
    id: 4,
    classId: 3,
    className: "Barbarian",
    campaignId: 7,
    name: "Path of the Storm",
    inherited: false,
    features: [],
    ...overrides,
  };
}

function group(overrides: Partial<SubclassGroupDTO>): SubclassGroupDTO {
  return {
    classId: 3,
    className: "Barbarian",
    classCampaignId: null,
    selectionFeatureName: "Primal Path",
    selectionLevel: 3,
    subclasses: [],
    ...overrides,
  };
}

// The same subclass (id 4) appears in its own class's group and, inherited,
// in the group of a homebrew class replacing it.
function twoGroups(): SubclassGroupDTO[] {
  return [
    group({ subclasses: [sub({})] }),
    group({
      classId: 9,
      className: "Barbarian (Homebrew)",
      classCampaignId: 7,
      subclasses: [sub({ inherited: true })],
    }),
  ];
}

beforeEach(() => {
  vi.clearAllMocks();
  vi.mocked(loadAuthData).mockResolvedValue({ id: 5, username: "dm", jwt: "token" });
  vi.mocked(characterSheetService.getSkillDefinitions).mockResolvedValue([]);
  vi.mocked(spellsService.getSpells).mockResolvedValue([]);
  vi.mocked(classesService.getClasses).mockResolvedValue([]);
});

describe("useSubclassesData", () => {
  it("exposesTheCampaignClassesForSpellChoices", async () => {
    vi.mocked(subclassesService.getSubclassGroups).mockResolvedValue([]);
    vi.mocked(classesService.getClasses).mockResolvedValue([
      { id: 4, name: "Wizard", campaignId: null } as never,
    ]);
    const { result } = renderHook(() => useSubclassesData(7));

    await waitFor(() => expect(result.current.spellClasses).toEqual([{ id: 4, name: "Wizard" }]));
    expect(classesService.getClasses).toHaveBeenCalledWith(7, 5);
    expect(result.current.referenceError).toBeNull();
  });

  it("loads the subclass groups for the current DM", async () => {
    vi.mocked(subclassesService.getSubclassGroups).mockResolvedValue(twoGroups());
    const { result } = renderHook(() => useSubclassesData(7));

    await waitFor(() => expect(result.current.loading).toBe(false));

    expect(subclassesService.getSubclassGroups).toHaveBeenCalledWith(7, 5);
    expect(result.current.groups).toEqual(twoGroups());
    expect(result.current.error).toBeNull();
  });

  it("loads skills and spells by default", async () => {
    vi.mocked(subclassesService.getSubclassGroups).mockResolvedValue([]);
    const { result } = renderHook(() => useSubclassesData(7));

    await waitFor(() => expect(result.current.loading).toBe(false));

    expect(characterSheetService.getSkillDefinitions).toHaveBeenCalled();
    expect(spellsService.getSpells).toHaveBeenCalledWith(7, 5);
  });

  it("skips the skills and spells with referenceData off", async () => {
    vi.mocked(subclassesService.getSubclassGroups).mockResolvedValue(twoGroups());
    const { result } = renderHook(() => useSubclassesData(7, { referenceData: false }));

    await waitFor(() => expect(result.current.loading).toBe(false));

    expect(result.current.groups).toEqual(twoGroups());
    expect(characterSheetService.getSkillDefinitions).not.toHaveBeenCalled();
    expect(spellsService.getSpells).not.toHaveBeenCalled();
  });

  it("surfaces a load failure", async () => {
    vi.mocked(subclassesService.getSubclassGroups).mockRejectedValue(new Error("boom"));
    const { result } = renderHook(() => useSubclassesData(7));

    await waitFor(() => expect(result.current.loading).toBe(false));

    expect(result.current.error).toBe("Failed to load subclasses.");
  });

  it("renameSubclass replaces the subclass in every group and keeps inherited per group", async () => {
    vi.mocked(subclassesService.getSubclassGroups).mockResolvedValue(twoGroups());
    vi.mocked(subclassesService.renameSubclass).mockResolvedValue(
      sub({ name: "Path of the Tempest" }),
    );
    const { result } = renderHook(() => useSubclassesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await act(async () => result.current.renameSubclass(4, "Path of the Tempest"));

    expect(subclassesService.renameSubclass).toHaveBeenCalledWith(7, 5, 4, "Path of the Tempest");
    const [own, replacing] = result.current.groups;
    expect(own.subclasses[0].name).toBe("Path of the Tempest");
    expect(own.subclasses[0].inherited).toBe(false);
    expect(replacing.subclasses[0].name).toBe("Path of the Tempest");
    expect(replacing.subclasses[0].inherited).toBe(true);
  });

  it("a tree call replaces the subclass in every group", async () => {
    vi.mocked(subclassesService.getSubclassGroups).mockResolvedValue(twoGroups());
    const feature = {
      id: 10, kind: "GRANTED" as const, name: "Storm Aura", level: 3, description: "d",
      maxUses: null, regainAt: null, actions: [], passives: [], options: [], pickCounts: [],
    };
    vi.mocked(subclassesService.createSubclassFeature).mockResolvedValue(
      sub({ features: [feature] }),
    );
    const { result } = renderHook(() => useSubclassesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await act(async () =>
      result.current.treeApiFor(4).createFeature({
        kind: "GRANTED", name: "Storm Aura", level: 3, description: "d",
      }),
    );

    expect(subclassesService.createSubclassFeature).toHaveBeenCalledWith(7, 5, 4, {
      kind: "GRANTED", name: "Storm Aura", level: 3, description: "d",
    });
    expect(result.current.groups[0].subclasses[0].features).toEqual([feature]);
    expect(result.current.groups[1].subclasses[0].features).toEqual([feature]);
    expect(result.current.groups[1].subclasses[0].inherited).toBe(true);
  });

  it("createSubclass calls the service and then reloads", async () => {
    vi.mocked(subclassesService.getSubclassGroups).mockResolvedValueOnce([group({})]);
    const created = sub({ id: 12, name: "Path of the Zealot" });
    vi.mocked(subclassesService.createSubclass).mockResolvedValue(created);
    const { result } = renderHook(() => useSubclassesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    vi.mocked(subclassesService.getSubclassGroups).mockResolvedValueOnce([
      group({ subclasses: [created] }),
    ]);
    let returned: SubclassDTO | undefined;
    await act(async () => {
      returned = await result.current.createSubclass(3, "Path of the Zealot");
    });

    expect(subclassesService.createSubclass).toHaveBeenCalledWith(7, 5, {
      classId: 3,
      name: "Path of the Zealot",
    });
    expect(returned).toEqual(created);
    expect(subclassesService.getSubclassGroups).toHaveBeenCalledTimes(2);
    expect(result.current.groups[0].subclasses).toEqual([created]);
  });

  it("a rejected deleteSubclass throws the server message", async () => {
    vi.mocked(subclassesService.getSubclassGroups).mockResolvedValue(twoGroups());
    vi.mocked(subclassesService.deleteSubclass).mockRejectedValue({
      isAxiosError: true,
      response: { data: { message: "Subclass is used by a character's class entry" } },
    });
    const { result } = renderHook(() => useSubclassesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await expect(act(async () => result.current.deleteSubclass(4))).rejects.toThrow(
      "Subclass is used by a character's class entry",
    );
  });

  it("createSubclass omits casterProgression when the caller doesn't pass it", async () => {
    vi.mocked(subclassesService.getSubclassGroups).mockResolvedValue([group({})]);
    const created = sub({ id: 12, name: "Path of the Zealot" });
    vi.mocked(subclassesService.createSubclass).mockResolvedValue(created);
    const { result } = renderHook(() => useSubclassesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await act(async () => {
      await result.current.createSubclass(3, "Path of the Zealot");
    });

    expect(subclassesService.createSubclass).toHaveBeenCalledWith(7, 5, {
      classId: 3,
      name: "Path of the Zealot",
    });
  });

  it("createSubclass forwards an explicit (possibly null) casterProgression", async () => {
    vi.mocked(subclassesService.getSubclassGroups).mockResolvedValue([group({})]);
    const created = sub({ id: 12, name: "Path of the Zealot" });
    vi.mocked(subclassesService.createSubclass).mockResolvedValue(created);
    const { result } = renderHook(() => useSubclassesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await act(async () => {
      await result.current.createSubclass(3, "Path of the Zealot", "THIRD");
    });

    expect(subclassesService.createSubclass).toHaveBeenCalledWith(7, 5, {
      classId: 3,
      name: "Path of the Zealot",
      casterProgression: "THIRD",
    });
  });

  it("setCasterProgression looks up the subclass's current name and PUTs both fields", async () => {
    vi.mocked(subclassesService.getSubclassGroups).mockResolvedValue(twoGroups());
    vi.mocked(subclassesService.renameSubclass).mockResolvedValue(
      sub({ casterProgression: "THIRD" }),
    );
    const { result } = renderHook(() => useSubclassesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await act(async () => result.current.setCasterProgression(4, "THIRD"));

    expect(subclassesService.renameSubclass).toHaveBeenCalledWith(
      7, 5, 4, "Path of the Storm", "THIRD",
    );
    expect(result.current.groups[0].subclasses[0].casterProgression).toBe("THIRD");
  });

  it("setSpellcastingAbility looks up the name and replaces the subclass", async () => {
    vi.mocked(subclassesService.getSubclassGroups).mockResolvedValue(twoGroups());
    vi.mocked(subclassesService.setSubclassSpellcastingAbility).mockResolvedValue(
      sub({ spellcastingAbility: "INT" }),
    );
    const { result } = renderHook(() => useSubclassesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await act(async () => result.current.setSpellcastingAbility(4, "INT"));

    expect(subclassesService.setSubclassSpellcastingAbility).toHaveBeenCalledWith(
      7, 5, 4, "Path of the Storm", "INT",
    );
    expect(result.current.groups[0].subclasses[0].spellcastingAbility).toBe("INT");
  });

  it("loadsAndSendsTheSpellListClass", async () => {
    vi.mocked(subclassesService.getSubclassGroups).mockResolvedValue(twoGroups());
    vi.mocked(subclassesService.setSubclassSpellList).mockResolvedValue(
      sub({ spellListClassId: 9 }),
    );
    const { result } = renderHook(() => useSubclassesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await act(async () => result.current.setSpellListClass(4, 9));

    expect(subclassesService.setSubclassSpellList).toHaveBeenCalledWith(
      7, 5, 4, "Path of the Storm", 9,
    );
    expect(result.current.groups[0].subclasses[0].spellListClassId).toBe(9);
  });

  it("setSpellListClass(null) clears a stored list and does nothing without one", async () => {
    vi.mocked(subclassesService.getSubclassGroups).mockResolvedValue(twoGroups());
    vi.mocked(subclassesService.setSubclassSpellList)
      .mockResolvedValueOnce(sub({ spellListClassId: 9 }))
      .mockResolvedValueOnce(sub({ spellListClassId: null }));
    const { result } = renderHook(() => useSubclassesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await act(async () => result.current.setSpellListClass(4, null));
    expect(subclassesService.setSubclassSpellList).not.toHaveBeenCalled();

    await act(async () => result.current.setSpellListClass(4, 9));
    await act(async () => result.current.setSpellListClass(4, null));
    expect(subclassesService.setSubclassSpellList).toHaveBeenLastCalledWith(
      7, 5, 4, "Path of the Storm", null,
    );
  });

  it("clearCasterProgression calls the DELETE route and replaces the subclass", async () => {
    vi.mocked(subclassesService.getSubclassGroups).mockResolvedValue(twoGroups());
    vi.mocked(subclassesService.clearSubclassCasterProgression).mockResolvedValue(
      sub({ casterProgression: null }),
    );
    const { result } = renderHook(() => useSubclassesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await act(async () => result.current.clearCasterProgression(4));

    expect(subclassesService.clearSubclassCasterProgression).toHaveBeenCalledWith(7, 5, 4);
    expect(result.current.groups[0].subclasses[0].casterProgression).toBeNull();
  });

  it("loadSubclassBudgets caches the real rows from the single-subclass GET", async () => {
    vi.mocked(subclassesService.getSubclassGroups).mockResolvedValue(twoGroups());
    const rows = [{ classLevel: 3, cantripsKnown: 2, spellsKnown: null }];
    vi.mocked(subclassesService.getSubclass).mockResolvedValue(sub({ budgets: rows }));
    const { result } = renderHook(() => useSubclassesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await act(async () => result.current.loadSubclassBudgets(4));

    expect(subclassesService.getSubclass).toHaveBeenCalledWith(7, 5, 4);
    expect(result.current.subclassBudgets[4]).toEqual(rows);
    expect(result.current.subclassBudgetsError[4] ?? null).toBeNull();
  });

  // Critical fix: a consumer gates "may this subclass save its budgets?" on
  // `subclassId in subclassBudgets`. While the GET is still in flight, that
  // key must stay absent -- otherwise a Save click during the pending
  // window would PUT the still-blank editor state and the backend would
  // delete every stored row.
  it("keeps the subclass out of the budgets cache while the GET is still pending", async () => {
    vi.mocked(subclassesService.getSubclassGroups).mockResolvedValue(twoGroups());
    let resolveGet!: (value: SubclassDTO) => void;
    vi.mocked(subclassesService.getSubclass).mockReturnValue(
      new Promise<SubclassDTO>((resolve) => {
        resolveGet = resolve;
      }),
    );
    const { result } = renderHook(() => useSubclassesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    let loadPromise!: Promise<void>;
    act(() => {
      loadPromise = result.current.loadSubclassBudgets(4);
    });

    expect(4 in result.current.subclassBudgets).toBe(false);

    const rows = [{ classLevel: 1, cantripsKnown: 1, spellsKnown: null }];
    await act(async () => {
      resolveGet(sub({ budgets: rows }));
      await loadPromise;
    });

    expect(result.current.subclassBudgets[4]).toEqual(rows);
  });

  // Critical fix: a rejected load must leave the subclass out of the cache
  // (so the save gate stays shut, not just "gets fixed on retry") and must
  // surface something a UI can actually show, instead of only
  // console.error swallowing it.
  it("records an error and keeps the subclass out of the cache when the GET rejects", async () => {
    vi.mocked(subclassesService.getSubclassGroups).mockResolvedValue(twoGroups());
    vi.mocked(subclassesService.getSubclass).mockRejectedValue({
      isAxiosError: true,
      response: { data: { message: "Failed to load spell budgets." } },
    });
    const { result } = renderHook(() => useSubclassesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await act(async () => result.current.loadSubclassBudgets(4));

    expect(result.current.subclassBudgets[4]).toBeUndefined();
    expect(result.current.subclassBudgetsError[4]).toBe("Failed to load spell budgets.");
  });

  it("createSubclass sends an explicit null casterProgression (the Inherit-from-class default)", async () => {
    vi.mocked(subclassesService.getSubclassGroups).mockResolvedValue([group({})]);
    const created = sub({ id: 12, name: "Path of the Zealot" });
    vi.mocked(subclassesService.createSubclass).mockResolvedValue(created);
    const { result } = renderHook(() => useSubclassesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await act(async () => {
      await result.current.createSubclass(3, "Path of the Zealot", null);
    });

    expect(subclassesService.createSubclass).toHaveBeenCalledWith(7, 5, {
      classId: 3,
      name: "Path of the Zealot",
      casterProgression: null,
    });
  });

  it("setSubclassBudgets PUTs the rows and replaces the subclass and cache", async () => {
    vi.mocked(subclassesService.getSubclassGroups).mockResolvedValue(twoGroups());
    const rows = [{ classLevel: 5, cantripsKnown: null, spellsKnown: 1 }];
    vi.mocked(subclassesService.setSubclassBudgets).mockResolvedValue(sub({ budgets: rows }));
    const { result } = renderHook(() => useSubclassesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await act(async () => result.current.setSubclassBudgets(4, rows));

    expect(subclassesService.setSubclassBudgets).toHaveBeenCalledWith(7, 5, 4, rows);
    expect(result.current.subclassBudgets[4]).toEqual(rows);
  });
});
