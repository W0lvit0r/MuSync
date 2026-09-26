import { describe, it, expect, vi, beforeEach } from "vitest";
import { api } from "@/services/authService";
import * as service from "./inventoryService";

vi.mock("@/services/authService", () => ({
  api: { get: vi.fn(), post: vi.fn(), put: vi.fn(), delete: vi.fn() },
}));

const mockedApi = vi.mocked(api, true);
const params = { params: { userId: 5 } };

beforeEach(() => {
  vi.clearAllMocks();
  mockedApi.get.mockResolvedValue({ data: "GET" });
  mockedApi.post.mockResolvedValue({ data: "POST" });
  mockedApi.put.mockResolvedValue({ data: "PUT" });
  mockedApi.delete.mockResolvedValue({ data: "DELETE" });
});

describe("inventoryService — base equipment and catalog", () => {
  it("loads base armors and weapons", async () => {
    expect(await service.getBaseArmors(1, 5)).toBe("GET");
    expect(mockedApi.get).toHaveBeenCalledWith("/1/base-armors", params);
    await service.getBaseWeapons(1, 5);
    expect(mockedApi.get).toHaveBeenCalledWith("/1/base-weapons", params);
  });

  it("passes catalog filters as query params", async () => {
    await service.getCatalog(1, 5);
    expect(mockedApi.get).toHaveBeenCalledWith("/1/catalog", params);
    await service.getCatalog(1, 5, { category: "GENERAL_ITEM", itemType: "INGREDIENTS" });
    expect(mockedApi.get).toHaveBeenLastCalledWith("/1/catalog", {
      params: { userId: 5, category: "GENERAL_ITEM", itemType: "INGREDIENTS" },
    });
  });

  it("gets, creates, updates and deletes items", async () => {
    await service.getCatalogItem(1, 5, 9);
    expect(mockedApi.get).toHaveBeenCalledWith("/1/catalog/9", params);
    expect(await service.createCatalogItem(1, 5, { name: "Rope" })).toBe("POST");
    expect(mockedApi.post).toHaveBeenCalledWith("/1/catalog", { name: "Rope" }, params);
    expect(await service.updateCatalogItem(1, 5, 9, { value: null })).toBe("PUT");
    expect(mockedApi.put).toHaveBeenCalledWith("/1/catalog/9", { value: null }, params);
    expect(await service.deleteCatalogItem(1, 5, 9)).toBeUndefined();
    expect(mockedApi.delete).toHaveBeenCalledWith("/1/catalog/9", params);
  });
});

describe("inventoryService — item abilities", () => {
  it("routes item actions and strips attack-only fields from non-attacks", async () => {
    await service.createItemAction(1, 5, 9, {
      actionType: "ACTION", isAttack: false, description: "Glow",
      attackModifier: 2, requiresAttunement: true,
    });
    expect(mockedApi.post).toHaveBeenCalledWith(
      "/1/catalog/9/actions",
      { actionType: "ACTION", isAttack: false, description: "Glow", requiresAttunement: true },
      params,
    );
    const attack = { actionType: "ACTION" as const, isAttack: true, description: "Hit", attackModifier: 1 };
    await service.updateItemAction(1, 5, 9, 3, attack);
    expect(mockedApi.put).toHaveBeenCalledWith("/1/catalog/9/actions/3", attack, params);
    await service.deleteItemAction(1, 5, 9, 3);
    expect(mockedApi.delete).toHaveBeenCalledWith("/1/catalog/9/actions/3", params);
  });

  it("routes item passives", async () => {
    const dto = { name: "Glow", description: "Light", requiresAttunement: false };
    await service.createItemPassive(1, 5, 9, dto);
    expect(mockedApi.post).toHaveBeenCalledWith("/1/catalog/9/passives", dto, params);
    await service.updateItemPassive(1, 5, 9, 4, dto);
    expect(mockedApi.put).toHaveBeenCalledWith("/1/catalog/9/passives/4", dto, params);
    await service.deleteItemPassive(1, 5, 9, 4);
    expect(mockedApi.delete).toHaveBeenCalledWith("/1/catalog/9/passives/4", params);
  });

  it("routes item effects with the effect type in the path", async () => {
    const dto = { effectType: "CONDITION" as const, condition: "BLINDED" as const, mode: "IMMUNE" as const };
    await service.createItemEffect(1, 5, 9, 4, dto);
    expect(mockedApi.post).toHaveBeenCalledWith("/1/catalog/9/passives/4/effects", dto, params);
    await service.updateItemEffect(1, 5, 9, 4, "CONDITION", 6, dto);
    expect(mockedApi.put).toHaveBeenCalledWith("/1/catalog/9/passives/4/effects/CONDITION/6", dto, params);
    await service.deleteItemEffect(1, 5, 9, 4, "CONDITION", 6);
    expect(mockedApi.delete).toHaveBeenCalledWith("/1/catalog/9/passives/4/effects/CONDITION/6", params);
  });
});

describe("inventoryService — inventories and actions", () => {
  it("loads the character picker, inventories and actions", async () => {
    await service.getInventoryCharacters(1, 5);
    expect(mockedApi.get).toHaveBeenCalledWith("/1/inventory/characters", params);
    await service.getCharacterInventory(1, 5, 7);
    expect(mockedApi.get).toHaveBeenCalledWith("/1/characters/7/inventory", params);
    await service.getPartyInventory(1, 5);
    expect(mockedApi.get).toHaveBeenCalledWith("/1/party-inventory", params);
    await service.getCharacterActions(1, 5, 7);
    expect(mockedApi.get).toHaveBeenCalledWith("/1/characters/7/actions", params);
  });

  it("mutates character entries by entry id", async () => {
    expect(await service.addInventoryItem(1, 5, 7, { catalogItemId: 160, quantity: 2 })).toBe("POST");
    expect(mockedApi.post).toHaveBeenCalledWith("/1/characters/7/inventory", { catalogItemId: 160, quantity: 2 }, params);
    await service.removeInventoryEntry(1, 5, 7, 30, 2);
    expect(mockedApi.post).toHaveBeenCalledWith("/1/characters/7/inventory/30/remove", { quantity: 2 }, params);
    await service.moveEntryToParty(1, 5, 7, 30, 1);
    expect(mockedApi.post).toHaveBeenCalledWith("/1/characters/7/inventory/30/move-to-party", { quantity: 1 }, params);
    expect(await service.setEntryAttunement(1, 5, 7, 30, true)).toBe("PUT");
    expect(mockedApi.put).toHaveBeenCalledWith("/1/characters/7/inventory/30/attunement", { attuned: true }, params);
  });
});
