import { describe, it, expect, vi, beforeEach } from "vitest";
import { renderHook, waitFor, act } from "@testing-library/react";
import { AxiosError, type InternalAxiosRequestConfig } from "axios";
import { useBackgroundsData } from "./useBackgroundsData";
import * as backgroundsService from "@/services/backgroundsService";
import * as featureTreeService from "@/services/featureTreeService";
import * as inventoryService from "@/services/inventoryService";
import * as characterSheetService from "@/services/characterSheetService";
import * as spellsService from "@/services/spellsService";
import { loadAuthData } from "@/utils/storage";
import { BackgroundDTO, BackgroundSummaryDTO } from "@/types/BackgroundsTypes";
import { CatalogItemDTO } from "@/types/InventoryTypes";

vi.mock("@/services/backgroundsService");
vi.mock("@/services/featureTreeService", async (importOriginal) => {
  const actual = await importOriginal<typeof import("@/services/featureTreeService")>();
  return { ...actual, treeCreateFeature: vi.fn() };
});
vi.mock("@/services/inventoryService", () => ({ getCatalog: vi.fn() }));
vi.mock("@/utils/storage");
vi.mock("@/services/characterSheetService", () => ({
  getSkillDefinitions: vi.fn(),
  getProficiencyLabels: vi.fn(),
}));
vi.mock("@/services/spellsService", () => ({ getSpells: vi.fn() }));

function background(overrides: Partial<BackgroundDTO> = {}): BackgroundDTO {
  return {
    id: 3, campaignId: 7, global: false, name: "Soldier (Nox)", description: null, gold: 10,
    features: [], equipment: [], ...overrides,
  };
}

const SUMMARY: BackgroundSummaryDTO = { id: 3, name: "Soldier (Nox)", global: false };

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
  vi.mocked(inventoryService.getCatalog).mockResolvedValue([{ id: 8, name: "Shortsword" } as CatalogItemDTO]);
});

async function renderLoaded() {
  const hook = renderHook(() => useBackgroundsData(7));
  await waitFor(() => expect(hook.result.current.loading).toBe(false));
  return hook;
}

describe("useBackgroundsData", () => {
  it("loads the list and the item catalogue as the DM", async () => {
    vi.mocked(backgroundsService.getBackgrounds).mockResolvedValue([SUMMARY]);
    const { result } = await renderLoaded();

    expect(backgroundsService.getBackgrounds).toHaveBeenCalledWith(7, 5);
    expect(inventoryService.getCatalog).toHaveBeenCalledWith(7, 5);
    expect(result.current.backgrounds).toEqual([SUMMARY]);
    await waitFor(() => expect(result.current.items).toEqual([{ id: 8, name: "Shortsword" }]));
  });

  it("reports a failed item list without losing the backgrounds", async () => {
    vi.mocked(backgroundsService.getBackgrounds).mockResolvedValue([SUMMARY]);
    vi.mocked(inventoryService.getCatalog).mockRejectedValue(new Error("boom"));
    const { result } = await renderLoaded();

    await waitFor(() => expect(result.current.itemsError).toBe("Failed to load the item list."));
    expect(result.current.backgrounds).toEqual([SUMMARY]);
  });

  it("selects one background", async () => {
    vi.mocked(backgroundsService.getBackgrounds).mockResolvedValue([SUMMARY]);
    vi.mocked(backgroundsService.getBackground).mockResolvedValue(background());
    const { result } = await renderLoaded();

    await act(async () => {
      await result.current.selectBackground(3);
    });
    expect(backgroundsService.getBackground).toHaveBeenCalledWith(7, 5, 3);
    expect(result.current.selected?.id).toBe(3);
  });

  it("creates, selecting the new background", async () => {
    vi.mocked(backgroundsService.getBackgrounds).mockResolvedValue([]);
    vi.mocked(backgroundsService.createBackground).mockResolvedValue(background());
    const { result } = await renderLoaded();

    await act(async () => {
      await result.current.createBackground({ name: "Soldier (Nox)", description: null, gold: 0, equipment: [] });
    });
    expect(result.current.backgrounds).toEqual([SUMMARY]);
    expect(result.current.selected?.id).toBe(3);
  });

  it("throws the server's message when a create is refused", async () => {
    vi.mocked(backgroundsService.getBackgrounds).mockResolvedValue([]);
    vi.mocked(backgroundsService.createBackground).mockRejectedValue(axiosError("Acolyte is an SRD background", 409));
    const { result } = await renderLoaded();

    await expect(
      result.current.createBackground({ name: "Acolyte", description: null, gold: 0, equipment: [] }),
    ).rejects.toThrow("Acolyte is an SRD background");
  });

  it("updates the detail and the list entry from the response", async () => {
    vi.mocked(backgroundsService.getBackgrounds).mockResolvedValue([SUMMARY]);
    vi.mocked(backgroundsService.getBackground).mockResolvedValue(background());
    vi.mocked(backgroundsService.updateBackground).mockResolvedValue(background({ name: "Veteran (Nox)" }));
    const { result } = await renderLoaded();
    await act(async () => {
      await result.current.selectBackground(3);
    });

    await act(async () => {
      await result.current.updateBackground(3, { name: "Veteran (Nox)", description: null, gold: 10, equipment: [] });
    });
    expect(result.current.selected?.name).toBe("Veteran (Nox)");
    expect(result.current.backgrounds[0].name).toBe("Veteran (Nox)");
  });

  it("deletes and clears the selection", async () => {
    vi.mocked(backgroundsService.getBackgrounds).mockResolvedValue([SUMMARY]);
    vi.mocked(backgroundsService.getBackground).mockResolvedValue(background());
    vi.mocked(backgroundsService.deleteBackground).mockResolvedValue(undefined);
    const { result } = await renderLoaded();
    await act(async () => {
      await result.current.selectBackground(3);
    });

    await act(async () => {
      await result.current.deleteBackground(3);
    });
    expect(result.current.backgrounds).toEqual([]);
    expect(result.current.selected).toBeNull();
  });

  it("creates a part under the background's own route and replaces the detail", async () => {
    vi.mocked(backgroundsService.getBackgrounds).mockResolvedValue([SUMMARY]);
    vi.mocked(backgroundsService.getBackground).mockResolvedValue(background());
    vi.mocked(featureTreeService.treeCreateFeature).mockResolvedValue(background({ name: "After tree call" }));
    const { result } = await renderLoaded();
    await act(async () => {
      await result.current.selectBackground(3);
    });

    const dto = { kind: "GRANTED" as const, level: 1, name: "Rank", description: "x" };
    await act(async () => {
      await result.current.treeApiFor(3).createFeature(dto);
    });
    expect(featureTreeService.treeCreateFeature).toHaveBeenCalledWith(7, 5, { kind: "background", id: 3 }, dto);
    expect(result.current.selected?.name).toBe("After tree call");
  });
});
