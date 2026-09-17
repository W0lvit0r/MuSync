import { describe, it, expect, vi, beforeEach } from "vitest";
import { act, renderHook, waitFor } from "@testing-library/react";
import { useInventoryData } from "./useInventoryData";
import * as inventoryService from "@/services/inventoryService";
import { loadAuthData } from "@/utils/storage";
import { apiError, makeEntry, makeItem } from "@/test/itemFixtures";
import { InventoryCharacterDTO, InventoryItemDTO } from "@/types/InventoryTypes";

vi.mock("@/services/inventoryService");
vi.mock("@/utils/storage");

const ivy: InventoryCharacterDTO = { characterId: 7, name: "Ivy", ownerId: 5, ownerName: "Anna" };
const gordon: InventoryCharacterDTO = { characterId: 9, name: "Gordon", ownerId: 6, ownerName: "Ben" };
const ivyEntries = [makeEntry({ id: 30 }), makeEntry({ id: 31, attuned: true })];
const partyEntries = [makeEntry({ id: 40, characterId: null, userId: 0 })];

beforeEach(() => {
  vi.clearAllMocks();
  vi.mocked(loadAuthData).mockResolvedValue({ id: 5, username: "anna", jwt: "t" });
  vi.mocked(inventoryService.getInventoryCharacters).mockResolvedValue([ivy, gordon]);
  vi.mocked(inventoryService.getCharacterInventory).mockResolvedValue(ivyEntries);
  vi.mocked(inventoryService.getPartyInventory).mockResolvedValue(partyEntries);
});

async function renderLoaded(autoSelectFirst: boolean) {
  const hook = renderHook(() => useInventoryData(1, { autoSelectFirst }));
  await waitFor(() => expect(hook.result.current.loading).toBe(false));
  return hook;
}

describe("useInventoryData", () => {
  it("loads the character list without selecting anything for the DM", async () => {
    const { result } = await renderLoaded(false);
    expect(inventoryService.getInventoryCharacters).toHaveBeenCalledWith(1, 5);
    expect(result.current.characters).toEqual([ivy, gordon]);
    expect(result.current.selection).toBeNull();
    expect(inventoryService.getCharacterInventory).not.toHaveBeenCalled();
  });

  it("auto-selects the first character for players", async () => {
    const { result } = await renderLoaded(true);
    await waitFor(() => expect(result.current.entries).toEqual(ivyEntries));
    expect(result.current.selection).toEqual({ kind: "character", characterId: 7 });
    expect(inventoryService.getCharacterInventory).toHaveBeenCalledWith(1, 5, 7);
    expect(result.current.attunedCount).toBe(1);
    expect(result.current.isOwnerOfSelected).toBe(true);
  });

  it("falls back to the party inventory when there is no character", async () => {
    vi.mocked(inventoryService.getInventoryCharacters).mockResolvedValue([]);
    const { result } = await renderLoaded(true);
    await waitFor(() => expect(result.current.entries).toEqual(partyEntries));
    expect(result.current.selection).toEqual({ kind: "party" });
  });

  it("loads the selected inventory and nothing for the catalog", async () => {
    const { result } = await renderLoaded(false);
    act(() => result.current.select({ kind: "party" }));
    await waitFor(() => expect(result.current.entries).toEqual(partyEntries));
    act(() => result.current.select({ kind: "catalog" }));
    expect(result.current.entries).toEqual([]);
    expect(result.current.entriesLoading).toBe(false);
  });

  it("knows whether the caller owns the selected character", async () => {
    const { result } = await renderLoaded(false);
    act(() => result.current.select({ kind: "character", characterId: 9 }));
    expect(result.current.selectedCharacter).toEqual(gordon);
    expect(result.current.isOwnerOfSelected).toBe(false);
  });

  it("ignores a response for a selection that is no longer current", async () => {
    let resolveIvy: (value: InventoryItemDTO[]) => void = () => {};
    vi.mocked(inventoryService.getCharacterInventory).mockReturnValue(
      new Promise<InventoryItemDTO[]>((resolve) => { resolveIvy = resolve; }),
    );
    const { result } = await renderLoaded(false);
    act(() => result.current.select({ kind: "character", characterId: 7 }));
    act(() => result.current.select({ kind: "party" }));
    await waitFor(() => expect(result.current.entries).toEqual(partyEntries));
    await act(async () => resolveIvy(ivyEntries));
    expect(result.current.entries).toEqual(partyEntries);
  });

  it("shows an inventory load error", async () => {
    vi.mocked(inventoryService.getPartyInventory).mockRejectedValue(apiError("only members of this campaign can view the party inventory", 403));
    const { result } = await renderLoaded(false);
    act(() => result.current.select({ kind: "party" }));
    await waitFor(() =>
      expect(result.current.entriesError).toBe("only members of this campaign can view the party inventory"),
    );
  });

  it("replaces the entries with the response of a mutation", async () => {
    const after = [makeEntry({ id: 30, attuned: true }), makeEntry({ id: 31, attuned: true })];
    vi.mocked(inventoryService.setEntryAttunement).mockResolvedValue(after);
    const { result } = await renderLoaded(true);
    await waitFor(() => expect(result.current.entries).toEqual(ivyEntries));
    await act(() => result.current.setAttunement(30, true));
    expect(inventoryService.setEntryAttunement).toHaveBeenCalledWith(1, 5, 7, 30, true);
    expect(result.current.entries).toEqual(after);
    expect(result.current.attunedCount).toBe(2);
  });

  it("surfaces a 409 from attunement and rethrows it", async () => {
    vi.mocked(inventoryService.setEntryAttunement).mockRejectedValue(
      apiError("A character can be attuned to at most 3 items.", 409),
    );
    const { result } = await renderLoaded(true);
    await waitFor(() => expect(result.current.entries).toEqual(ivyEntries));
    await act(async () => {
      await expect(result.current.setAttunement(30, true)).rejects.toThrow(
        "A character can be attuned to at most 3 items.",
      );
    });
    expect(result.current.mutationError).toBe("A character can be attuned to at most 3 items.");
    expect(result.current.entries).toEqual(ivyEntries);
  });

  it("routes remove and move by entry id", async () => {
    vi.mocked(inventoryService.removeInventoryEntry).mockResolvedValue([]);
    vi.mocked(inventoryService.moveEntryToParty).mockResolvedValue([]);
    const { result } = await renderLoaded(true);
    await waitFor(() => expect(result.current.entries).toEqual(ivyEntries));
    await act(() => result.current.removeEntry(30, 2));
    expect(inventoryService.removeInventoryEntry).toHaveBeenCalledWith(1, 5, 7, 30, 2);
    await act(() => result.current.moveToParty(31, 1));
    expect(inventoryService.moveEntryToParty).toHaveBeenCalledWith(1, 5, 7, 31, 1);
  });

  it("throws add errors without setting mutationError", async () => {
    vi.mocked(inventoryService.addInventoryItem).mockRejectedValue(
      apiError("at most 20 copies of an attunable item can be added at once"),
    );
    const { result } = await renderLoaded(true);
    await waitFor(() => expect(result.current.entries).toEqual(ivyEntries));
    await act(async () => {
      await expect(result.current.addItem(414, 21)).rejects.toThrow(
        "at most 20 copies of an attunable item can be added at once",
      );
    });
    expect(inventoryService.addInventoryItem).toHaveBeenCalledWith(1, 5, 7, { catalogItemId: 414, quantity: 21 });
    expect(result.current.mutationError).toBeNull();
  });

  it("loads the catalog for the add modal", async () => {
    vi.mocked(inventoryService.getCatalog).mockResolvedValue([makeItem()]);
    const { result } = await renderLoaded(true);
    await act(() => result.current.loadCatalog());
    expect(inventoryService.getCatalog).toHaveBeenCalledWith(1, 5);
    expect(result.current.catalog).toHaveLength(1);
  });

  it("reports a failed character list", async () => {
    vi.mocked(inventoryService.getInventoryCharacters).mockRejectedValue(new Error("boom"));
    const { result } = await renderLoaded(false);
    expect(result.current.loadError).toBe("Failed to load characters.");
  });
});
