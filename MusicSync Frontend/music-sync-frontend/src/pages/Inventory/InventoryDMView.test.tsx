import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent, within } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import InventoryDMView from "./InventoryDMView";
import * as inventoryDataModule from "@/hooks/useInventoryData";
import * as itemCatalogModule from "@/hooks/useItemCatalog";
import { makeEntry, makeItem, makeWeaponItem } from "@/test/itemFixtures";

vi.mock("@/hooks/useInventoryData");
vi.mock("@/hooks/useItemCatalog", async (importOriginal) => {
  const actual = await importOriginal<typeof import("@/hooks/useItemCatalog")>();
  return { ...actual, useItemCatalog: vi.fn() };
});

type InventoryData = ReturnType<typeof inventoryDataModule.useInventoryData>;
type ItemCatalog = ReturnType<typeof itemCatalogModule.useItemCatalog>;

function inventoryData(overrides: Partial<InventoryData> = {}): InventoryData {
  return {
    userId: 5,
    characters: [
      { characterId: 7, name: "Ivy", ownerId: 6, ownerName: "Anna" },
      { characterId: 8, name: "Rook", ownerId: 5, ownerName: "Dee" },
    ],
    loading: false,
    loadError: null,
    selection: null,
    selectedCharacter: null,
    isOwnerOfSelected: false,
    select: vi.fn(),
    entries: [],
    entriesLoading: false,
    entriesError: null,
    mutationError: null,
    attunedCount: 0,
    catalog: [],
    loadCatalog: vi.fn(),
    addItem: vi.fn(),
    removeEntry: vi.fn(),
    moveToParty: vi.fn(),
    setAttunement: vi.fn(),
    ...overrides,
  };
}

function itemCatalog(overrides: Partial<ItemCatalog> = {}): ItemCatalog {
  const noop = vi.fn();
  return {
    catalog: [makeItem({ id: 1, name: "Torch" }), makeWeaponItem({ id: 2, campaignId: null })],
    baseArmors: [],
    baseWeapons: [],
    loading: false,
    error: null,
    skillDefinitions: [],
    spells: [],
    referenceError: null,
    createItem: noop, updateItem: noop, deleteItem: noop,
    createAction: noop, updateAction: noop, deleteAction: noop,
    createPassive: noop, updatePassive: noop, deletePassive: noop,
    createEffect: noop, updateEffect: noop, deleteEffect: noop,
    ...overrides,
  };
}

function renderView() {
  return render(
    <MemoryRouter>
      <InventoryDMView campaignId={1} isOwner="1" />
    </MemoryRouter>,
  );
}

beforeEach(() => {
  vi.clearAllMocks();
  vi.mocked(itemCatalogModule.useItemCatalog).mockReturnValue(itemCatalog());
});

describe("InventoryDMView", () => {
  it("lists every character, the party and the catalog", () => {
    const data = inventoryData();
    vi.mocked(inventoryDataModule.useInventoryData).mockReturnValue(data);
    renderView();
    const nav = screen.getByRole("navigation", { name: "Inventories" });
    expect(within(nav).getByRole("button", { name: "Ivy · Anna" })).toBeInTheDocument();
    expect(within(nav).getByRole("button", { name: "Party Inventory" })).toBeInTheDocument();
    fireEvent.click(within(nav).getByRole("button", { name: "Item Catalog" }));
    expect(data.select).toHaveBeenCalledWith({ kind: "catalog" });
    expect(screen.queryByRole("button", { name: "+ Add Item" })).not.toBeInTheDocument();
    expect(screen.getByRole("button", { name: "+ Create Item" })).toBeInTheDocument();
    expect(inventoryDataModule.useInventoryData).toHaveBeenCalledWith(1, { autoSelectFirst: false });
  });

  it("shows a character's inventory with remove and attunement, move only for own characters", () => {
    const sword = makeEntry({ id: 31, catalogItem: makeWeaponItem(), attuned: true });
    vi.mocked(inventoryDataModule.useInventoryData).mockReturnValue(
      inventoryData({
        selection: { kind: "character", characterId: 7 },
        selectedCharacter: { characterId: 7, name: "Ivy", ownerId: 6, ownerName: "Anna" },
        entries: [sword],
        attunedCount: 1,
      }),
    );
    renderView();
    expect(screen.getByRole("button", { name: "+ Add Item" })).toBeInTheDocument();
    expect(screen.getByText("1/3 attuned")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Remove" })).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Move to Party" })).not.toBeInTheDocument();
  });

  it("offers move to party on the DM's own character", () => {
    vi.mocked(inventoryDataModule.useInventoryData).mockReturnValue(
      inventoryData({
        selection: { kind: "character", characterId: 8 },
        entries: [makeEntry({ id: 30 })],
        isOwnerOfSelected: true,
      }),
    );
    renderView();
    expect(screen.getByRole("button", { name: "Move to Party" })).toBeInTheDocument();
  });

  it("shows the party inventory without controls", () => {
    vi.mocked(inventoryDataModule.useInventoryData).mockReturnValue(
      inventoryData({ selection: { kind: "party" }, entries: [makeEntry({ id: 40, characterId: null, userId: 0 })] }),
    );
    renderView();
    expect(screen.queryByText(/attuned$/)).not.toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Remove" })).not.toBeInTheDocument();
  });

  it("shows the catalog and the selected item's details", () => {
    vi.mocked(inventoryDataModule.useInventoryData).mockReturnValue(
      inventoryData({ selection: { kind: "catalog" } }),
    );
    renderView();
    fireEvent.click(screen.getByRole("button", { name: /Torch/ }));
    expect(screen.getByRole("button", { name: "Edit item" })).toBeInTheDocument();
  });

  it("opens item details from an inventory card", () => {
    vi.mocked(inventoryDataModule.useInventoryData).mockReturnValue(
      inventoryData({ selection: { kind: "party" }, entries: [makeEntry({ id: 40, characterId: null })] }),
    );
    renderView();
    fireEvent.click(screen.getByRole("button", { name: "Torch" }));
    expect(screen.getByRole("button", { name: "Close" })).toBeInTheDocument();
  });

  it("opens the create form", () => {
    vi.mocked(inventoryDataModule.useInventoryData).mockReturnValue(inventoryData());
    renderView();
    fireEvent.click(screen.getByRole("button", { name: "+ Create Item" }));
    expect(screen.getByRole("heading", { name: "Create Item" })).toBeInTheDocument();
  });
});
