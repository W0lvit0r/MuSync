import { describe, it, expect, vi, beforeEach } from "vitest";
import { renderHook, waitFor, act } from "@testing-library/react";
import { useSubclassesData } from "./useSubclassesData";
import * as subclassesService from "@/services/subclassesService";
import * as characterSheetService from "@/services/characterSheetService";
import * as spellsService from "@/services/spellsService";
import { loadAuthData } from "@/utils/storage";
import { SubclassDTO, SubclassGroupDTO } from "@/types/ClassesTypes";

vi.mock("@/services/subclassesService", async (importOriginal) => {
  const actual =
    await importOriginal<typeof import("@/services/subclassesService")>();
  return {
    ...actual,
    getSubclassGroups: vi.fn(),
    createSubclass: vi.fn(),
    renameSubclass: vi.fn(),
    deleteSubclass: vi.fn(),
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
});

describe("useSubclassesData", () => {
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
});
