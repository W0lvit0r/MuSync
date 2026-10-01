import { describe, it, expect, vi, beforeEach } from "vitest";
import { renderHook, waitFor, act } from "@testing-library/react";
import { useClassesData } from "./useClassesData";
import * as classesService from "@/services/classesService";
import * as characterSheetService from "@/services/characterSheetService";
import * as spellsService from "@/services/spellsService";
import { loadAuthData } from "@/utils/storage";
import { ClassDTO, PassiveDTO } from "@/types/ClassesTypes";

vi.mock("@/services/classesService", async (importOriginal) => {
  const actual =
    await importOriginal<typeof import("@/services/classesService")>();
  return {
    ...actual,
    getClasses: vi.fn(),
    createClass: vi.fn(),
    renameClass: vi.fn(),
    setClassBudgets: vi.fn(),
    setClassReplaces: vi.fn(),
    copyClass: vi.fn(),
    deleteClass: vi.fn(),
    createFeature: vi.fn(),
    updateFeature: vi.fn(),
    deleteFeature: vi.fn(),
    createAction: vi.fn(),
    updateAction: vi.fn(),
    deleteAction: vi.fn(),
    createPassive: vi.fn(),
    updatePassive: vi.fn(),
    deletePassive: vi.fn(),
    createEffect: vi.fn(),
    updateEffect: vi.fn(),
    deleteEffect: vi.fn(),
    createOption: vi.fn(),
  };
});
vi.mock("@/utils/storage");
vi.mock("@/services/characterSheetService", () => ({
  getSkillDefinitions: vi.fn(),
}));
vi.mock("@/services/spellsService", () => ({
  getSpells: vi.fn(),
}));

function cls(overrides: Partial<ClassDTO>): ClassDTO {
  return {
    id: 1,
    campaignId: 7,
    name: "Barbarian",
    casterProgression: null,
    hitDie: null,
    mainAbilities: [],
    savingThrowProficiencies: [],
    spellcastingAbility: null,
    replacesClassId: null,
    budgets: [],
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
  vi.mocked(characterSheetService.getSkillDefinitions).mockResolvedValue([
    { id: 3, name: "Acrobatics", mainAbility: "DEX" },
  ]);
  vi.mocked(spellsService.getSpells).mockResolvedValue([
    { id: 42, campaignId: null, name: "Fireball", level: 3 },
  ]);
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

  it("updateClass forwards the payload verbatim through renameClass and replaces the class from the response", async () => {
    vi.mocked(classesService.getClasses).mockResolvedValue([cls({ id: 1, name: "Barbarian" })]);
    vi.mocked(classesService.renameClass)
      .mockResolvedValueOnce(cls({ id: 1, name: "Barbarian", casterProgression: "HALF" }))
      .mockResolvedValueOnce(cls({ id: 1, name: "Barbarian", casterProgression: null }));
    const { result } = renderHook(() => useClassesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await act(async () =>
      result.current.updateClass(1, { name: "Barbarian", casterProgression: "HALF" }),
    );
    expect(classesService.renameClass).toHaveBeenNthCalledWith(
      1, 7, 5, 1, { name: "Barbarian", casterProgression: "HALF" },
    );
    expect(result.current.classes[0].casterProgression).toBe("HALF");

    // A payload that omits casterProgression -- e.g. an untouched dropdown --
    // must reach the service with the key genuinely absent, not coerced.
    await act(async () => result.current.updateClass(1, { name: "Barbarian" }));
    expect(classesService.renameClass).toHaveBeenNthCalledWith(
      2, 7, 5, 1, { name: "Barbarian" },
    );
    expect(result.current.classes[0].casterProgression).toBeNull();
  });

  it("updateClass falls back to a class-rules message when the error has none", async () => {
    vi.mocked(classesService.getClasses).mockResolvedValue([cls({ id: 1 })]);
    vi.mocked(classesService.renameClass).mockRejectedValue(new Error("boom"));
    const { result } = renderHook(() => useClassesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await expect(
      act(async () => result.current.updateClass(1, { name: "Barbarian" })),
    ).rejects.toThrow("Failed to save class rules.");
  });

  it("updateBudgets sends the rows and replaces the class with the returned DTO", async () => {
    vi.mocked(classesService.getClasses).mockResolvedValue([cls({ id: 1 }), cls({ id: 2 })]);
    const rows = [{ classLevel: 1, cantripsKnown: 2, spellsKnown: null }];
    vi.mocked(classesService.setClassBudgets).mockResolvedValue(cls({ id: 1, budgets: rows }));
    const { result } = renderHook(() => useClassesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await act(async () => result.current.updateBudgets(1, rows));

    expect(classesService.setClassBudgets).toHaveBeenCalledWith(7, 5, 1, rows);
    expect(result.current.classes[0].budgets).toEqual(rows);
    expect(result.current.classes[1].budgets).toEqual([]);
  });

  it("updateBudgets surfaces the backend's message", async () => {
    vi.mocked(classesService.getClasses).mockResolvedValue([cls({ id: 1 })]);
    vi.mocked(classesService.setClassBudgets).mockRejectedValue({
      isAxiosError: true,
      response: { data: { message: "classLevel must be between 1 and 20" } },
    });
    const { result } = renderHook(() => useClassesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await expect(
      act(async () => result.current.updateBudgets(1, [])),
    ).rejects.toThrow("classLevel must be between 1 and 20");
  });

  it("setReplaces sends the link and replaces the class with the returned DTO", async () => {
    vi.mocked(classesService.getClasses).mockResolvedValue([cls({ id: 1 }), cls({ id: 3, campaignId: null })]);
    vi.mocked(classesService.setClassReplaces).mockResolvedValue(cls({ id: 1, replacesClassId: 3 }));
    const { result } = renderHook(() => useClassesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await act(async () => result.current.setReplaces(1, 3));

    expect(classesService.setClassReplaces).toHaveBeenCalledWith(7, 5, 1, 3);
    expect(result.current.classes[0].replacesClassId).toBe(3);
  });

  it("setReplaces passes null through to clear the link", async () => {
    vi.mocked(classesService.getClasses).mockResolvedValue([cls({ id: 1, replacesClassId: 3 })]);
    vi.mocked(classesService.setClassReplaces).mockResolvedValue(cls({ id: 1, replacesClassId: null }));
    const { result } = renderHook(() => useClassesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await act(async () => result.current.setReplaces(1, null));

    expect(classesService.setClassReplaces).toHaveBeenCalledWith(7, 5, 1, null);
    expect(result.current.classes[0].replacesClassId).toBeNull();
  });

  it("setReplaces surfaces the backend's message", async () => {
    vi.mocked(classesService.getClasses).mockResolvedValue([cls({ id: 1 })]);
    vi.mocked(classesService.setClassReplaces).mockRejectedValue({
      isAxiosError: true,
      response: { data: { message: "'Priest' already replaces Cleric in this campaign" } },
    });
    const { result } = renderHook(() => useClassesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await expect(act(async () => result.current.setReplaces(1, 3))).rejects.toThrow(
      "'Priest' already replaces Cleric in this campaign",
    );
  });

  it("copyClass appends the copy and returns it", async () => {
    vi.mocked(classesService.getClasses).mockResolvedValue([cls({ id: 3, campaignId: null, name: "Cleric" })]);
    const copy = cls({ id: 9, name: "Cleric (Homebrew)", replacesClassId: 3 });
    vi.mocked(classesService.copyClass).mockResolvedValue(copy);
    const { result } = renderHook(() => useClassesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    let returned: ClassDTO | undefined;
    await act(async () => {
      returned = await result.current.copyClass(3);
    });

    expect(classesService.copyClass).toHaveBeenCalledWith(7, 5, 3);
    expect(returned).toEqual(copy);
    expect(result.current.classes.map((c) => c.id)).toEqual([3, 9]);
  });

  it("copyClass falls back to a generic message", async () => {
    vi.mocked(classesService.getClasses).mockResolvedValue([cls({ id: 3, campaignId: null })]);
    vi.mocked(classesService.copyClass).mockRejectedValue(new Error("boom"));
    const { result } = renderHook(() => useClassesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await expect(act(async () => result.current.copyClass(3))).rejects.toThrow(
      "Failed to copy class.",
    );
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
      features: [{ id: 10, name: "Rage", level: 1, description: "Rage", maxUses: 2, regainAt: "LONG_REST", actions: [], passives: [], kind: "GRANTED", options: [], pickCounts: [] }],
    });
    vi.mocked(classesService.createFeature).mockResolvedValue(updated);
    const { result } = renderHook(() => useClassesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await act(async () =>
      result.current.createFeature(1, { kind: "GRANTED", name: "Rage", level: 1, description: "Rage", maxUses: 2, regainAt: "LONG_REST" }),
    );

    expect(classesService.createFeature).toHaveBeenCalledWith(
      7, 5, 1, { kind: "GRANTED", name: "Rage", level: 1, description: "Rage", maxUses: 2, regainAt: "LONG_REST" },
    );
    expect(result.current.classes[0].features).toHaveLength(1);
  });

  it("deleteFeature replaces the class with the returned full tree", async () => {
    vi.mocked(classesService.getClasses).mockResolvedValue([
      cls({ id: 1, features: [{ id: 10, name: "Rage", level: 1, description: "Rage", maxUses: null, regainAt: null, actions: [], passives: [], kind: "GRANTED", options: [], pickCounts: [] }] }),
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
      cls({ id: 1, features: [{ id: 10, name: "Rage", level: 1, description: "Rage", maxUses: null, regainAt: null, actions: [], passives: [], kind: "GRANTED", options: [], pickCounts: [] }] }),
    ]);
    const updated = cls({
      id: 1,
      features: [{
        id: 10, name: "Rage", level: 1, description: "Rage", maxUses: null, regainAt: null,
        actions: [{ id: 100, name: "Rage", actionType: "BONUS_ACTION", isAttack: false, description: "Rage", parentActionId: null, mainAbility: null, range: null, durationAmount: null, durationUnit: null, damages: [], requiresAttunement: false, attackModifier: null, weaponAttack: false }], passives: [], kind: "GRANTED", options: [], pickCounts: [],
      }],
    });
    vi.mocked(classesService.createAction).mockResolvedValue(updated);
    const { result } = renderHook(() => useClassesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await act(async () =>
      result.current.createAction(1, 10, { name: "Rage", actionType: "BONUS_ACTION", isAttack: false, description: "Rage" }),
    );

    expect(classesService.createAction).toHaveBeenCalledWith(
      7, 5, 1, 10, { name: "Rage", actionType: "BONUS_ACTION", isAttack: false, description: "Rage" },
    );
    expect(result.current.classes[0].features[0].actions).toHaveLength(1);
  });

  it("deleteAction replaces the class with the returned full tree", async () => {
    vi.mocked(classesService.getClasses).mockResolvedValue([
      cls({
        id: 1,
        features: [{
          id: 10, name: "Rage", level: 1, description: "Rage", maxUses: null, regainAt: null,
          actions: [{ id: 100, name: "Rage", actionType: "BONUS_ACTION", isAttack: false, description: "Rage", parentActionId: null, mainAbility: null, range: null, durationAmount: null, durationUnit: null, damages: [], requiresAttunement: false, attackModifier: null, weaponAttack: false }], passives: [], kind: "GRANTED", options: [], pickCounts: [],
        }],
      }),
    ]);
    vi.mocked(classesService.deleteAction).mockResolvedValue(
      cls({ id: 1, features: [{ id: 10, name: "Rage", level: 1, description: "Rage", maxUses: null, regainAt: null, actions: [], passives: [], kind: "GRANTED", options: [], pickCounts: [] }] }),
    );
    const { result } = renderHook(() => useClassesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await act(async () => result.current.deleteAction(1, 10, 100));

    expect(classesService.deleteAction).toHaveBeenCalledWith(7, 5, 1, 10, 100);
    expect(result.current.classes[0].features[0].actions).toHaveLength(0);
  });

  it("loads skill definitions and the campaign's spells alongside the classes", async () => {
    vi.mocked(classesService.getClasses).mockResolvedValue([]);
    const { result } = renderHook(() => useClassesData(7));
    await waitFor(() => expect(result.current.spells).toHaveLength(1));

    expect(spellsService.getSpells).toHaveBeenCalledWith(7, 5);
    expect(characterSheetService.getSkillDefinitions).toHaveBeenCalled();
    expect(result.current.skillDefinitions).toEqual([
      { id: 3, name: "Acrobatics", mainAbility: "DEX" },
    ]);
    expect(result.current.referenceError).toBeNull();
  });

  it("keeps the classes usable when reference data fails to load", async () => {
    vi.mocked(classesService.getClasses).mockResolvedValue([cls({ id: 1 })]);
    vi.mocked(spellsService.getSpells).mockRejectedValue(new Error("boom"));
    const { result } = renderHook(() => useClassesData(7));
    await waitFor(() => expect(result.current.referenceError).not.toBeNull());

    expect(result.current.classes).toHaveLength(1);
    expect(result.current.error).toBeNull();
    expect(result.current.referenceError).toBe("Failed to load spells and skills.");
  });

  const passive: PassiveDTO = { id: 50, name: "Unarmored Defense", description: "d", effects: [], requiresAttunement: false };
  const featureWith = (passives: PassiveDTO[]) =>
    cls({ id: 1, features: [{ id: 10, name: "Unarmored Defense", level: 1, description: "UD", maxUses: null, regainAt: null, actions: [], passives, kind: "GRANTED", options: [], pickCounts: [] }] });

  it("createPassive replaces the class with the returned full tree", async () => {
    vi.mocked(classesService.getClasses).mockResolvedValue([featureWith([])]);
    vi.mocked(classesService.createPassive).mockResolvedValue(featureWith([passive]));
    const { result } = renderHook(() => useClassesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await act(async () =>
      result.current.createPassive(1, 10, { name: "Unarmored Defense", description: "d" }),
    );

    expect(classesService.createPassive).toHaveBeenCalledWith(
      7, 5, 1, 10, { name: "Unarmored Defense", description: "d" },
    );
    expect(result.current.classes[0].features[0].passives).toHaveLength(1);
  });

  it("updatePassive and deletePassive pass the passive id through", async () => {
    vi.mocked(classesService.getClasses).mockResolvedValue([featureWith([passive])]);
    vi.mocked(classesService.updatePassive).mockResolvedValue(featureWith([{ ...passive, name: "UD" }]));
    vi.mocked(classesService.deletePassive).mockResolvedValue(featureWith([]));
    const { result } = renderHook(() => useClassesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await act(async () => result.current.updatePassive(1, 10, 50, { name: "UD", description: "d" }));
    expect(classesService.updatePassive).toHaveBeenCalledWith(7, 5, 1, 10, 50, { name: "UD", description: "d" });
    expect(result.current.classes[0].features[0].passives[0].name).toBe("UD");

    await act(async () => result.current.deletePassive(1, 10, 50));
    expect(classesService.deletePassive).toHaveBeenCalledWith(7, 5, 1, 10, 50);
    expect(result.current.classes[0].features[0].passives).toHaveLength(0);
  });

  it("effect mutators pass the effect type and id through and replace the class", async () => {
    const withEffect = featureWith([{
      ...passive,
      effects: [{ id: 300, effectType: "CONDITION", condition: "POISONED", mode: "IMMUNE" }],
    }]);
    const dto = { effectType: "CONDITION" as const, condition: "POISONED" as const, mode: "IMMUNE" as const };
    vi.mocked(classesService.getClasses).mockResolvedValue([featureWith([passive])]);
    vi.mocked(classesService.createEffect).mockResolvedValue(withEffect);
    vi.mocked(classesService.updateEffect).mockResolvedValue(withEffect);
    vi.mocked(classesService.deleteEffect).mockResolvedValue(featureWith([passive]));
    const { result } = renderHook(() => useClassesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await act(async () => result.current.createEffect(1, 10, 50, dto));
    expect(classesService.createEffect).toHaveBeenCalledWith(7, 5, 1, 10, 50, dto);
    expect(result.current.classes[0].features[0].passives[0].effects).toHaveLength(1);

    await act(async () => result.current.updateEffect(1, 10, 50, "CONDITION", 300, dto));
    expect(classesService.updateEffect).toHaveBeenCalledWith(7, 5, 1, 10, 50, "CONDITION", 300, dto);

    await act(async () => result.current.deleteEffect(1, 10, 50, "CONDITION", 300));
    expect(classesService.deleteEffect).toHaveBeenCalledWith(7, 5, 1, 10, 50, "CONDITION", 300);
    expect(result.current.classes[0].features[0].passives[0].effects).toHaveLength(0);
  });

  it("createEffect surfaces the backend's validation message", async () => {
    vi.mocked(classesService.getClasses).mockResolvedValue([featureWith([passive])]);
    vi.mocked(classesService.createEffect).mockRejectedValue({
      isAxiosError: true,
      response: { data: { message: "spellId must reference a global spell or one of this campaign's." } },
    });
    const { result } = renderHook(() => useClassesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await expect(
      act(async () =>
        result.current.createEffect(1, 10, 50, { effectType: "SPELL", spellId: 1, accessType: "PERMANENT" }),
      ),
    ).rejects.toThrow("spellId must reference a global spell or one of this campaign's.");
  });

  it("createOption replaces the class with the returned full tree", async () => {
    vi.mocked(classesService.getClasses).mockResolvedValue([cls({ id: 1, name: "Before" })]);
    vi.mocked(classesService.createOption).mockResolvedValue(cls({ id: 1, name: "After" }));
    const { result } = renderHook(() => useClassesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await act(async () => result.current.createOption(1, 20, { name: "Archery", description: "+2" }));

    expect(classesService.createOption).toHaveBeenCalledWith(7, 5, 1, 20, { name: "Archery", description: "+2" });
    expect(result.current.classes[0].name).toBe("After");
  });

  it("createOption falls back to its own message when the error has none", async () => {
    vi.mocked(classesService.getClasses).mockResolvedValue([cls({ id: 1 })]);
    vi.mocked(classesService.createOption).mockRejectedValue(new Error("boom"));
    const { result } = renderHook(() => useClassesData(7));
    await waitFor(() => expect(result.current.loading).toBe(false));

    await expect(
      act(async () => result.current.createOption(1, 20, { name: "Archery", description: "+2" })),
    ).rejects.toThrow("Failed to create option.");
  });
});
