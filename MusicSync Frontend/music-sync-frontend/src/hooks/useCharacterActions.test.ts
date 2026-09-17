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
  itemName: "Ember Longsword", action: sword.actions[0],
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
