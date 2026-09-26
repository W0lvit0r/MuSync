import { describe, it, expect, vi, beforeEach } from "vitest";
import { renderHook, waitFor, act } from "@testing-library/react";
import { AxiosError, type InternalAxiosRequestConfig } from "axios";
import { useFeatsData } from "./useFeatsData";
import * as featsService from "@/services/featsService";
import * as featureTreeService from "@/services/featureTreeService";
import * as classesService from "@/services/classesService";
import * as characterSheetService from "@/services/characterSheetService";
import * as spellsService from "@/services/spellsService";
import { loadAuthData } from "@/utils/storage";
import { ClassDTO, FeatureDTO } from "@/types/ClassesTypes";
import { FeatDTO, FeatSummaryDTO } from "@/types/FeatsTypes";

vi.mock("@/services/featsService");
vi.mock("@/services/featureTreeService", async (importOriginal) => {
  const actual = await importOriginal<typeof import("@/services/featureTreeService")>();
  return { ...actual, treeCreateSelection: vi.fn() };
});
vi.mock("@/services/classesService", async (importOriginal) => {
  const actual = await importOriginal<typeof import("@/services/classesService")>();
  return { ...actual, getClasses: vi.fn() };
});
vi.mock("@/utils/storage");
vi.mock("@/services/characterSheetService", () => ({
  getSkillDefinitions: vi.fn(),
  getProficiencyLabels: vi.fn(),
}));
vi.mock("@/services/spellsService", () => ({ getSpells: vi.fn() }));

function feat(overrides: Partial<FeatDTO> = {}): FeatDTO {
  return {
    id: 3,
    campaignId: 7,
    global: false,
    name: "Tough (Nox)",
    description: null,
    repeatable: false,
    prerequisites: [],
    features: [],
    ...overrides,
  };
}

const SUMMARY: FeatSummaryDTO = { id: 3, name: "Tough (Nox)", global: false, repeatable: false };

function axiosError(message: string, status: number): AxiosError {
  const config = {} as InternalAxiosRequestConfig;
  return new AxiosError(`Request failed with status code ${status}`, "ERR_BAD_REQUEST", config, undefined, {
    data: { message },
    status,
    statusText: "",
    headers: {},
    config,
  });
}

beforeEach(() => {
  vi.clearAllMocks();
  vi.mocked(loadAuthData).mockResolvedValue({ id: 5, username: "dm", jwt: "token" });
  vi.mocked(characterSheetService.getSkillDefinitions).mockResolvedValue([]);
  vi.mocked(characterSheetService.getProficiencyLabels).mockResolvedValue({
    armorProficiencies: {},
    weaponProficiencies: {},
    toolProficiencies: {},
    languages: {},
  });
  vi.mocked(spellsService.getSpells).mockResolvedValue([]);
  vi.mocked(classesService.getClasses).mockResolvedValue([{ id: 4, name: "Wizard" } as ClassDTO]);
});

async function renderLoaded() {
  const hook = renderHook(() => useFeatsData(7));
  await waitFor(() => expect(hook.result.current.loading).toBe(false));
  return hook;
}

describe("useFeatsData", () => {
  it("loads the list and the reference data as the DM", async () => {
    vi.mocked(featsService.getFeats).mockResolvedValue([SUMMARY]);

    const { result } = await renderLoaded();

    expect(featsService.getFeats).toHaveBeenCalledWith(7, 5);
    expect(result.current.feats.map((f) => f.name)).toEqual(["Tough (Nox)"]);
    await waitFor(() => expect(result.current.classes).toEqual([{ id: 4, name: "Wizard" }]));
    expect(result.current.proficiencyLabels).not.toBeNull();
  });

  it("selecting a feat loads its detail", async () => {
    vi.mocked(featsService.getFeats).mockResolvedValue([SUMMARY]);
    vi.mocked(featsService.getFeat).mockResolvedValue(feat());
    const { result } = await renderLoaded();

    await act(() => result.current.selectFeat(3));

    expect(featsService.getFeat).toHaveBeenCalledWith(7, 5, 3);
    expect(result.current.selected?.name).toBe("Tough (Nox)");
  });

  it("a nested Selection replaces the selected feat", async () => {
    vi.mocked(featsService.getFeats).mockResolvedValue([SUMMARY]);
    vi.mocked(featsService.getFeat).mockResolvedValue(feat());
    vi.mocked(featureTreeService.treeCreateSelection).mockResolvedValue(
      feat({ features: [{ id: 30, name: "Cantrips" } as FeatureDTO] }),
    );
    const { result } = await renderLoaded();
    await act(() => result.current.selectFeat(3));

    await act(() =>
      result.current.treeApiFor(3).createSelection(21, { kind: "CHOICE", level: 1, description: "x" }),
    );

    expect(featureTreeService.treeCreateSelection).toHaveBeenCalledWith(
      7, 5, { kind: "feat", id: 3 }, 21, expect.anything(),
    );
    expect(result.current.selected?.features.map((f) => f.name)).toEqual(["Cantrips"]);
  });

  it("a rename updates the list entry and the detail", async () => {
    vi.mocked(featsService.getFeats).mockResolvedValue([SUMMARY]);
    vi.mocked(featsService.getFeat).mockResolvedValue(feat());
    vi.mocked(featsService.updateFeat).mockResolvedValue(feat({ name: "Hardy (Nox)" }));
    const { result } = await renderLoaded();
    await act(() => result.current.selectFeat(3));

    await act(() =>
      result.current.updateFeat(3, { name: "Hardy (Nox)", description: null, repeatable: false, prerequisites: [] }),
    );

    expect(result.current.feats[0].name).toBe("Hardy (Nox)");
    expect(result.current.selected?.name).toBe("Hardy (Nox)");
  });

  it("create surfaces the server's 409 message", async () => {
    vi.mocked(featsService.getFeats).mockResolvedValue([]);
    vi.mocked(featsService.createFeat).mockRejectedValue(axiosError("Tough is an SRD feat", 409));
    const { result } = await renderLoaded();

    await expect(
      result.current.createFeat({ name: "Tough", description: null, repeatable: false, prerequisites: [] }),
    ).rejects.toThrow("Tough is an SRD feat");
  });

  it("create adds and selects the new feat", async () => {
    vi.mocked(featsService.getFeats).mockResolvedValue([]);
    vi.mocked(featsService.createFeat).mockResolvedValue(feat());
    const { result } = await renderLoaded();

    await act(async () => {
      await result.current.createFeat({ name: "Tough (Nox)", description: null, repeatable: false, prerequisites: [] });
    });

    expect(result.current.feats).toEqual([SUMMARY]);
    expect(result.current.selected?.id).toBe(3);
  });

  it("delete removes the feat and clears the selection", async () => {
    vi.mocked(featsService.getFeats).mockResolvedValue([SUMMARY]);
    vi.mocked(featsService.getFeat).mockResolvedValue(feat());
    vi.mocked(featsService.deleteFeat).mockResolvedValue(undefined);
    const { result } = await renderLoaded();
    await act(() => result.current.selectFeat(3));

    await act(() => result.current.deleteFeat(3));

    expect(featsService.deleteFeat).toHaveBeenCalledWith(7, 5, 3);
    expect(result.current.feats).toEqual([]);
    expect(result.current.selected).toBeNull();
  });
});
