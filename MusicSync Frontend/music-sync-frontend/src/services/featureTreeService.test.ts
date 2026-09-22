import { describe, it, expect, vi, beforeEach } from "vitest";
import { api } from "@/services/authService";
import {
  rootPath,
  treeCreateAction,
  treeCreateOption,
  treeUpdateEffect,
} from "./featureTreeService";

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

describe("featureTreeService", () => {
  it("rootPath builds a class or subclass root path", () => {
    expect(rootPath(7, { kind: "class", id: 3 })).toBe("/7/classes/3");
    expect(rootPath(7, { kind: "subclass", id: 4 })).toBe("/7/subclasses/4");
    expect(rootPath(7, { kind: "species", id: 9 })).toBe("/7/species/9");
  });

  it("treeCreateAction posts to the root's features/actions URL, stripping attack-only fields from a non-attack body", async () => {
    mockedApi.post.mockResolvedValue({ data: {} });
    const dto = {
      actionType: "BONUS_ACTION" as const,
      isAttack: false,
      description: "Rage",
      range: 5,
    };
    await treeCreateAction(7, 5, { kind: "subclass", id: 4 }, 10, dto);
    expect(mockedApi.post).toHaveBeenCalledWith(
      "/7/subclasses/4/features/10/actions",
      { actionType: "BONUS_ACTION", isAttack: false, description: "Rage" },
      { params: { userId: 5 } },
    );
  });

  it("treeUpdateEffect puts to the root's typed effect URL, stripping irrelevant effect fields", async () => {
    mockedApi.put.mockResolvedValue({ data: {} });
    const dto = {
      effectType: "SPELL" as const,
      spellId: 42,
      accessType: "PERMANENT" as const,
      maxUses: 1,
      regainAt: "LONG_REST" as const,
    };
    await treeUpdateEffect(7, 5, { kind: "subclass", id: 4 }, 10, 20, "CONDITION", 30, dto);
    expect(mockedApi.put).toHaveBeenCalledWith(
      "/7/subclasses/4/features/10/passives/20/effects/CONDITION/30",
      { effectType: "SPELL", spellId: 42, accessType: "PERMANENT" },
      { params: { userId: 5 } },
    );
  });

  it("treeCreateOption posts to the root choice's options URL", async () => {
    mockedApi.post.mockResolvedValue({ data: {} });
    const dto = { name: "Archery", description: "+2", maxUses: 1, regainAt: "SHORT_REST" as const };
    await treeCreateOption(7, 5, { kind: "subclass", id: 4 }, 20, dto);
    expect(mockedApi.post).toHaveBeenCalledWith(
      "/7/subclasses/4/features/20/options",
      dto,
      { params: { userId: 5 } },
    );
  });
});
