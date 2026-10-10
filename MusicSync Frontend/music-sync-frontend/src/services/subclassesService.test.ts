import { describe, it, expect, vi, beforeEach } from "vitest";
import { api } from "@/services/authService";
import {
  getSubclassGroups,
  getSubclass,
  createSubclass,
  renameSubclass,
  deleteSubclass,
  clearSubclassCasterProgression,
  setSubclassSpellcastingAbility,
  setSubclassSpellList,
  setSubclassBudgets,
  createSubclassAction,
  createSubclassFeature,
} from "./subclassesService";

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

describe("subclassesService", () => {
  it("getSubclassGroups fetches the campaign's subclass groups", async () => {
    mockedApi.get.mockResolvedValue({ data: [] });
    const result = await getSubclassGroups(7, 5);
    expect(mockedApi.get).toHaveBeenCalledWith("/7/subclasses", {
      params: { userId: 5 },
    });
    expect(result).toEqual([]);
  });

  it("createSubclass posts classId and name", async () => {
    const created = { id: 4, name: "Path of the Storm" };
    mockedApi.post.mockResolvedValue({ data: created });
    const result = await createSubclass(7, 5, { classId: 3, name: "Path of the Storm" });
    expect(mockedApi.post).toHaveBeenCalledWith(
      "/7/subclasses",
      { classId: 3, name: "Path of the Storm" },
      { params: { userId: 5 } },
    );
    expect(result).toBe(created);
  });

  it("renameSubclass puts the new name to the subclass's URL", async () => {
    const updated = { id: 4, name: "Renamed" };
    mockedApi.put.mockResolvedValue({ data: updated });
    const result = await renameSubclass(7, 5, 4, "Renamed");
    expect(mockedApi.put).toHaveBeenCalledWith(
      "/7/subclasses/4",
      { name: "Renamed" },
      { params: { userId: 5 } },
    );
    expect(result).toBe(updated);
  });

  it("deleteSubclass deletes the subclass's URL", async () => {
    mockedApi.delete.mockResolvedValue({ data: undefined });
    await deleteSubclass(7, 5, 4);
    expect(mockedApi.delete).toHaveBeenCalledWith("/7/subclasses/4", {
      params: { userId: 5 },
    });
  });

  it("renameSubclass omits casterProgression from the body when not given", async () => {
    const updated = { id: 4, name: "Renamed" };
    mockedApi.put.mockResolvedValue({ data: updated });
    await renameSubclass(7, 5, 4, "Renamed");
    expect(mockedApi.put).toHaveBeenCalledWith(
      "/7/subclasses/4",
      { name: "Renamed" },
      { params: { userId: 5 } },
    );
  });

  it("renameSubclass sends casterProgression explicitly when given", async () => {
    const updated = { id: 4, name: "Path of the Storm", casterProgression: "THIRD" };
    mockedApi.put.mockResolvedValue({ data: updated });
    const result = await renameSubclass(7, 5, 4, "Path of the Storm", "THIRD");
    expect(mockedApi.put).toHaveBeenCalledWith(
      "/7/subclasses/4",
      { name: "Path of the Storm", casterProgression: "THIRD" },
      { params: { userId: 5 } },
    );
    expect(result).toBe(updated);
  });

  it("setSubclassSpellcastingAbility PUTs name and ability only", async () => {
    const updated = { id: 4, spellcastingAbility: "INT" };
    mockedApi.put.mockResolvedValue({ data: updated });
    const result = await setSubclassSpellcastingAbility(7, 5, 4, "Arcane Trickster", "INT");
    expect(mockedApi.put).toHaveBeenCalledWith(
      "/7/subclasses/4",
      { name: "Arcane Trickster", spellcastingAbility: "INT" },
      { params: { userId: 5 } },
    );
    expect(result).toBe(updated);
  });

  it("setSubclassSpellList PUTs the name and the list class id", async () => {
    const updated = { id: 4, spellListClassId: 9 };
    mockedApi.put.mockResolvedValue({ data: updated });
    const result = await setSubclassSpellList(7, 5, 4, "Eldritch Knight", 9);
    expect(mockedApi.put).toHaveBeenCalledWith(
      "/7/subclasses/4",
      { name: "Eldritch Knight", spellListClassId: 9 },
      { params: { userId: 5 } },
    );
    expect(result).toBe(updated);
  });

  it("setSubclassSpellList with null sends clearSpellListClass and no id", async () => {
    mockedApi.put.mockResolvedValue({ data: { id: 4 } });
    await setSubclassSpellList(7, 5, 4, "Eldritch Knight", null);
    expect(mockedApi.put).toHaveBeenCalledWith(
      "/7/subclasses/4",
      { name: "Eldritch Knight", clearSpellListClass: true },
      { params: { userId: 5 } },
    );
  });

  it("getSubclass fetches the single subclass's URL", async () => {
    const fetched = { id: 4, name: "Path of the Storm", budgets: [] };
    mockedApi.get.mockResolvedValue({ data: fetched });
    const result = await getSubclass(7, 5, 4);
    expect(mockedApi.get).toHaveBeenCalledWith("/7/subclasses/4", {
      params: { userId: 5 },
    });
    expect(result).toBe(fetched);
  });

  it("clearSubclassCasterProgression deletes the caster-progression route", async () => {
    const updated = { id: 4, casterProgression: null };
    mockedApi.delete.mockResolvedValue({ data: updated });
    const result = await clearSubclassCasterProgression(7, 5, 4);
    expect(mockedApi.delete).toHaveBeenCalledWith("/7/subclasses/4/caster-progression", {
      params: { userId: 5 },
    });
    expect(result).toBe(updated);
  });

  it("setSubclassBudgets puts the rows to the subclass's budgets route", async () => {
    const rows = [{ classLevel: 1, cantripsKnown: 2, spellsKnown: null }];
    const updated = { id: 4, budgets: rows };
    mockedApi.put.mockResolvedValue({ data: updated });
    const result = await setSubclassBudgets(7, 5, 4, rows);
    expect(mockedApi.put).toHaveBeenCalledWith(
      "/7/subclasses/4/budgets",
      { rows },
      { params: { userId: 5 } },
    );
    expect(result).toBe(updated);
  });

  it("createSubclassFeature posts under the subclass root", async () => {
    mockedApi.post.mockResolvedValue({ data: { id: 4 } });
    const dto = { kind: "GRANTED" as const, name: "Storm Aura", level: 3, description: "d" };
    await createSubclassFeature(7, 5, 4, dto);
    expect(mockedApi.post).toHaveBeenCalledWith("/7/subclasses/4/features", dto, {
      params: { userId: 5 },
    });
  });

  it("createSubclassAction posts to the feature's actions under the subclass root", async () => {
    const updated = { id: 4 };
    mockedApi.post.mockResolvedValue({ data: updated });
    const dto = { name: "Zap", actionType: "ACTION" as const, isAttack: false, description: "d" };
    const result = await createSubclassAction(7, 5, 4, 10, dto);
    expect(mockedApi.post).toHaveBeenCalledWith(
      "/7/subclasses/4/features/10/actions",
      dto,
      { params: { userId: 5 } },
    );
    expect(result).toBe(updated);
  });
});
