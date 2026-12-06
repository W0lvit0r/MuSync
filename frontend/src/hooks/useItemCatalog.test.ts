import { describe, it, expect, vi, beforeEach } from "vitest";
import { act, renderHook, waitFor } from "@testing-library/react";
import { bindItemHandlers, useItemCatalog } from "./useItemCatalog";
import * as inventoryService from "@/services/inventoryService";
import * as characterSheetService from "@/services/characterSheetService";
import * as spellsService from "@/services/spellsService";
import { apiError, makeBaseArmor, makeBaseWeapon, makeItem, makePassive } from "@/test/itemFixtures";

vi.mock("@/services/inventoryService");
vi.mock("@/services/characterSheetService", () => ({ getSkillDefinitions: vi.fn() }));
vi.mock("@/services/spellsService", () => ({ getSpells: vi.fn() }));

const torch = makeItem({ id: 1, name: "Torch" });
const rope = makeItem({ id: 2, name: "Rope" });

beforeEach(() => {
  vi.clearAllMocks();
  vi.mocked(inventoryService.getCatalog).mockResolvedValue([torch, rope]);
  vi.mocked(inventoryService.getBaseArmors).mockResolvedValue([makeBaseArmor()]);
  vi.mocked(inventoryService.getBaseWeapons).mockResolvedValue([makeBaseWeapon()]);
  vi.mocked(characterSheetService.getSkillDefinitions).mockResolvedValue([]);
  vi.mocked(spellsService.getSpells).mockResolvedValue([]);
});

async function renderLoaded() {
  const hook = renderHook(() => useItemCatalog(1, 5));
  await waitFor(() => expect(hook.result.current.loading).toBe(false));
  return hook;
}

describe("useItemCatalog", () => {
  it("does nothing until a user id is known", () => {
    renderHook(() => useItemCatalog(1, null));
    expect(inventoryService.getCatalog).not.toHaveBeenCalled();
  });

  it("loads catalog, bases and reference data", async () => {
    const { result } = await renderLoaded();
    expect(inventoryService.getCatalog).toHaveBeenCalledWith(1, 5);
    expect(result.current.catalog).toHaveLength(2);
    expect(result.current.baseArmors).toHaveLength(1);
    expect(result.current.baseWeapons).toHaveLength(1);
    expect(spellsService.getSpells).toHaveBeenCalledWith(1, 5);
  });

  it("reports a catalog load failure", async () => {
    vi.mocked(inventoryService.getCatalog).mockRejectedValue(new Error("boom"));
    const { result } = await renderLoaded();
    expect(result.current.error).toBe("Failed to load the item catalog.");
  });

  it("keeps the catalog when reference data fails", async () => {
    vi.mocked(spellsService.getSpells).mockRejectedValue(new Error("boom"));
    const { result } = await renderLoaded();
    await waitFor(() => expect(result.current.referenceError).toBe("Failed to load spells and skills."));
    expect(result.current.catalog).toHaveLength(2);
  });

  it("adds a created item and returns it", async () => {
    const created = makeItem({ id: 3, name: "Lamp" });
    vi.mocked(inventoryService.createCatalogItem).mockResolvedValue(created);
    const { result } = await renderLoaded();
    let returned;
    await act(async () => {
      returned = await result.current.createItem({ name: "Lamp" });
    });
    expect(returned).toBe(created);
    expect(result.current.catalog.map((i) => i.id)).toEqual([1, 2, 3]);
  });

  it("replaces an item with the response of an ability mutation", async () => {
    const updated = { ...torch, passives: [makePassive({ id: 9 })] };
    vi.mocked(inventoryService.createItemPassive).mockResolvedValue(updated);
    const { result } = await renderLoaded();
    await act(() => result.current.createPassive(1, { name: "Glow", description: "Light" }));
    expect(inventoryService.createItemPassive).toHaveBeenCalledWith(1, 5, 1, { name: "Glow", description: "Light" });
    expect(result.current.catalog[0].passives).toHaveLength(1);
  });

  it("removes a deleted item", async () => {
    vi.mocked(inventoryService.deleteCatalogItem).mockResolvedValue(undefined);
    const { result } = await renderLoaded();
    await act(() => result.current.deleteItem(2));
    expect(result.current.catalog.map((i) => i.id)).toEqual([1]);
  });

  it("throws the server message", async () => {
    vi.mocked(inventoryService.deleteCatalogItem).mockRejectedValue(
      apiError("this item is still used by an inventory, an ingredient holding or a recipe; remove it there first", 409),
    );
    const { result } = await renderLoaded();
    await expect(result.current.deleteItem(2)).rejects.toThrow(
      "this item is still used by an inventory, an ingredient holding or a recipe; remove it there first",
    );
    expect(result.current.catalog).toHaveLength(2);
  });

  it("bindItemHandlers binds the item id", async () => {
    vi.mocked(inventoryService.updateItemAction).mockResolvedValue(torch);
    const { result } = await renderLoaded();
    const handlers = bindItemHandlers(result.current, 1);
    const dto = { actionType: "ACTION" as const, isAttack: false, description: "Glow" };
    await act(() => handlers.updateAction(3, dto));
    expect(inventoryService.updateItemAction).toHaveBeenCalledWith(1, 5, 1, 3, dto);
  });

  it("routes effect mutations with the effect type", async () => {
    vi.mocked(inventoryService.deleteItemEffect).mockResolvedValue(torch);
    const { result } = await renderLoaded();
    await act(() => result.current.deleteEffect(1, 4, "SPELL", 6));
    expect(inventoryService.deleteItemEffect).toHaveBeenCalledWith(1, 5, 1, 4, "SPELL", 6);
  });
});
