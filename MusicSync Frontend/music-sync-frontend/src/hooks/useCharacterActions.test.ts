import { describe, it, expect, vi, beforeEach } from "vitest";
import { act, renderHook, waitFor } from "@testing-library/react";
import { useCharacterActions } from "./useCharacterActions";
import * as inventoryService from "@/services/inventoryService";
import { loadAuthData } from "@/utils/storage";
import { apiError, makeEntry, makeWeaponItem } from "@/test/itemFixtures";
import { CharacterActionDTO } from "@/types/InventoryTypes";

vi.mock("@/services/inventoryService");
vi.mock("@/utils/storage");

const sword = makeWeaponItem();
const entry = makeEntry({ id: 31, catalogItem: sword });
const attack: CharacterActionDTO = {
  sourceType: "ITEM", inventoryEntryId: 31, catalogItemId: 414,
  itemName: "Ember Longsword",
  featureId: null, featureName: null, featureMaxUses: null, featureRegainAt: null,
  classEntryId: null, className: null,
  action: sword.actions[0],
};

const rage: CharacterActionDTO = {
  sourceType: "FEATURE", inventoryEntryId: null, catalogItemId: null, itemName: null,
  featureId: 12, featureName: "Rage", featureMaxUses: 2, featureRegainAt: "LONG_REST",
  classEntryId: 60, className: "Barbarian",
  action: sword.actions[0],
};

beforeEach(() => {
  vi.clearAllMocks();
  vi.mocked(loadAuthData).mockResolvedValue({ id: 5, username: "anna", jwt: "t" });
  vi.mocked(inventoryService.getCharacterActions).mockResolvedValue([attack]);
  vi.mocked(inventoryService.getCharacterInventory).mockResolvedValue([entry]);
});

describe("useCharacterActions", () => {
  it("loads the actions and the inventory they come from", async () => {
    const { result } = renderHook(() => useCharacterActions(1, 7));
    await waitFor(() => expect(result.current.loading).toBe(false));
    expect(inventoryService.getCharacterActions).toHaveBeenCalledWith(1, 5, 7);
    expect(inventoryService.getCharacterInventory).toHaveBeenCalledWith(1, 5, 7);
    expect(result.current.actions).toEqual([attack]);
    expect(result.current.entriesById.get(31)).toBe(entry);
  });

  it("handles a mixed list of ITEM and FEATURE rows without throwing", async () => {
    vi.mocked(inventoryService.getCharacterActions).mockResolvedValue([attack, rage]);
    const { result } = renderHook(() => useCharacterActions(1, 7));
    await waitFor(() => expect(result.current.loading).toBe(false));
    expect(result.current.error).toBeNull();
    expect(result.current.actions).toEqual([attack, rage]);
    // ITEM row still resolves through entriesById by its inventoryEntryId.
    expect(result.current.entriesById.get(31)).toBe(entry);
    // FEATURE row's inventoryEntryId is null; looking it up must not throw
    // and simply misses (Map.get(null) on a Map<number, InventoryItemDTO>).
    expect(result.current.entriesById.get(rage.inventoryEntryId as unknown as number)).toBeUndefined();
  });

  it("reloads on demand", async () => {
    const { result } = renderHook(() => useCharacterActions(1, 7));
    await waitFor(() => expect(result.current.loading).toBe(false));
    vi.mocked(inventoryService.getCharacterActions).mockResolvedValue([]);
    await act(() => result.current.reload());
    expect(result.current.actions).toEqual([]);
  });

  it("reports errors", async () => {
    vi.mocked(inventoryService.getCharacterActions).mockRejectedValue(
      apiError("only the character's owner or the campaign's DM can view this character's actions", 403),
    );
    const { result } = renderHook(() => useCharacterActions(1, 7));
    await waitFor(() => expect(result.current.loading).toBe(false));
    expect(result.current.error).toBe(
      "only the character's owner or the campaign's DM can view this character's actions",
    );
  });
});
