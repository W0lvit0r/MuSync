import { describe, it, expect, vi, beforeEach } from "vitest";
import { renderHook, waitFor, act } from "@testing-library/react";
import { useClassesData } from "./useClassesData";
import * as classesService from "@/services/classesService";
import { loadAuthData } from "@/utils/storage";
import { ClassDTO } from "@/types/ClassesTypes";

vi.mock("@/services/classesService", async (importOriginal) => {
  const actual =
    await importOriginal<typeof import("@/services/classesService")>();
  return {
    ...actual,
    getClasses: vi.fn(),
    createClass: vi.fn(),
    renameClass: vi.fn(),
    deleteClass: vi.fn(),
    createFeature: vi.fn(),
    updateFeature: vi.fn(),
    deleteFeature: vi.fn(),
    createAction: vi.fn(),
    updateAction: vi.fn(),
    deleteAction: vi.fn(),
  };
});
vi.mock("@/utils/storage");

function cls(overrides: Partial<ClassDTO>): ClassDTO {
  return {
    id: 1,
    campaignId: 7,
    name: "Barbarian",
    features: [],
    ...overrides,
  };
}

beforeEach(() => {
  vi.clearAllMocks();
  vi.mocked(loadAuthData).mockResolvedValue({
    id: 5,
    username: "dm",
    jwt: "token",
  });
});

describe("useClassesData", () => {
  it("loads the class list for the current user on mount", async () => {
    vi.mocked(classesService.getClasses).mockResolvedValue([cls({ id: 1 })]);
    const { result } = renderHook(() => useClassesData(7));

    await waitFor(() => expect(result.current.loading).toBe(false));

    expect(classesService.getClasses).toHaveBeenCalledWith(7, 5);
    expect(result.current.classes).toHaveLength(1);
  });

  it("selectClass sets selectedClass by finding it in the list", async () => {
    vi.mocked(classesService.getClasses).mockResolvedValue([
      cls({ id: 1, name: "Barbarian" }),
      cls({ id: 2, name: "Wizard" }),
    ]);
    const { result } = renderHook(() => useClassesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    act(() => result.current.selectClass(2));

    expect(result.current.selectedClassId).toBe(2);
    expect(result.current.selectedClass?.name).toBe("Wizard");
  });

  it("createClass appends the created class and selects it", async () => {
    vi.mocked(classesService.getClasses).mockResolvedValue([]);
    const created = cls({ id: 9, name: "Rogue" });
    vi.mocked(classesService.createClass).mockResolvedValue(created);
    const { result } = renderHook(() => useClassesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await act(async () => result.current.createClass("Rogue"));

    expect(classesService.createClass).toHaveBeenCalledWith(7, 5, { name: "Rogue" });
    expect(result.current.classes).toHaveLength(1);
    expect(result.current.selectedClassId).toBe(9);
  });

  it("createClass surfaces a 409's message and leaves the list untouched", async () => {
    vi.mocked(classesService.getClasses).mockResolvedValue([cls({ id: 1 })]);
    vi.mocked(classesService.createClass).mockRejectedValue({
      isAxiosError: true,
      response: { data: { message: "A class with that name already exists." } },
    });
    const { result } = renderHook(() => useClassesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await expect(
      act(async () => result.current.createClass("Barbarian")),
    ).rejects.toThrow("A class with that name already exists.");
    expect(result.current.classes).toHaveLength(1);
  });

  it("renameClass replaces the class in place", async () => {
    vi.mocked(classesService.getClasses).mockResolvedValue([cls({ id: 1, name: "Barbarian" })]);
    vi.mocked(classesService.renameClass).mockResolvedValue(cls({ id: 1, name: "Berserker" }));
    const { result } = renderHook(() => useClassesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await act(async () => result.current.renameClass(1, "Berserker"));

    expect(result.current.classes[0].name).toBe("Berserker");
  });

  it("deleteClass removes the class and clears selection if it was selected", async () => {
    vi.mocked(classesService.getClasses).mockResolvedValue([cls({ id: 1 })]);
    vi.mocked(classesService.deleteClass).mockResolvedValue(undefined);
    const { result } = renderHook(() => useClassesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));
    act(() => result.current.selectClass(1));

    await act(async () => result.current.deleteClass(1));

    expect(result.current.classes).toHaveLength(0);
    expect(result.current.selectedClassId).toBeNull();
  });

  it("createFeature replaces the class with the returned full tree", async () => {
    vi.mocked(classesService.getClasses).mockResolvedValue([cls({ id: 1, features: [] })]);
    const updated = cls({
      id: 1,
      features: [{ id: 10, level: 1, description: "Rage", maxUses: 2, regainAt: "LONG_REST", actions: [] }],
    });
    vi.mocked(classesService.createFeature).mockResolvedValue(updated);
    const { result } = renderHook(() => useClassesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await act(async () =>
      result.current.createFeature(1, { level: 1, description: "Rage", maxUses: 2, regainAt: "LONG_REST" }),
    );

    expect(classesService.createFeature).toHaveBeenCalledWith(
      7, 5, 1, { level: 1, description: "Rage", maxUses: 2, regainAt: "LONG_REST" },
    );
    expect(result.current.classes[0].features).toHaveLength(1);
  });

  it("deleteFeature replaces the class with the returned full tree", async () => {
    vi.mocked(classesService.getClasses).mockResolvedValue([
      cls({ id: 1, features: [{ id: 10, level: 1, description: "Rage", maxUses: null, regainAt: null, actions: [] }] }),
    ]);
    vi.mocked(classesService.deleteFeature).mockResolvedValue(cls({ id: 1, features: [] }));
    const { result } = renderHook(() => useClassesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await act(async () => result.current.deleteFeature(1, 10));

    expect(classesService.deleteFeature).toHaveBeenCalledWith(7, 5, 1, 10);
    expect(result.current.classes[0].features).toHaveLength(0);
  });

  it("createAction replaces the class with the returned full tree", async () => {
    vi.mocked(classesService.getClasses).mockResolvedValue([
      cls({ id: 1, features: [{ id: 10, level: 1, description: "Rage", maxUses: null, regainAt: null, actions: [] }] }),
    ]);
    const updated = cls({
      id: 1,
      features: [{
        id: 10, level: 1, description: "Rage", maxUses: null, regainAt: null,
        actions: [{ id: 100, actionType: "BONUS_ACTION", isAttack: false, description: "Rage", parentActionId: null, mainAbility: null, range: null, durationAmount: null, durationUnit: null, damages: [] }],
      }],
    });
    vi.mocked(classesService.createAction).mockResolvedValue(updated);
    const { result } = renderHook(() => useClassesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await act(async () =>
      result.current.createAction(1, 10, { actionType: "BONUS_ACTION", isAttack: false, description: "Rage" }),
    );

    expect(classesService.createAction).toHaveBeenCalledWith(
      7, 5, 1, 10, { actionType: "BONUS_ACTION", isAttack: false, description: "Rage" },
    );
    expect(result.current.classes[0].features[0].actions).toHaveLength(1);
  });

  it("deleteAction replaces the class with the returned full tree", async () => {
    vi.mocked(classesService.getClasses).mockResolvedValue([
      cls({
        id: 1,
        features: [{
          id: 10, level: 1, description: "Rage", maxUses: null, regainAt: null,
          actions: [{ id: 100, actionType: "BONUS_ACTION", isAttack: false, description: "Rage", parentActionId: null, mainAbility: null, range: null, durationAmount: null, durationUnit: null, damages: [] }],
        }],
      }),
    ]);
    vi.mocked(classesService.deleteAction).mockResolvedValue(
      cls({ id: 1, features: [{ id: 10, level: 1, description: "Rage", maxUses: null, regainAt: null, actions: [] }] }),
    );
    const { result } = renderHook(() => useClassesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await act(async () => result.current.deleteAction(1, 10, 100));

    expect(classesService.deleteAction).toHaveBeenCalledWith(7, 5, 1, 10, 100);
    expect(result.current.classes[0].features[0].actions).toHaveLength(0);
  });
});
