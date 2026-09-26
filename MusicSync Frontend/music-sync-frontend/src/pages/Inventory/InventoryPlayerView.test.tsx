import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import InventoryPlayerView from "./InventoryPlayerView";
import * as inventoryDataModule from "@/hooks/useInventoryData";
import { makeEntry, makeWeaponItem } from "@/test/itemFixtures";

vi.mock("@/hooks/useInventoryData");

type InventoryData = ReturnType<typeof inventoryDataModule.useInventoryData>;

function inventoryData(overrides: Partial<InventoryData> = {}): InventoryData {
  return {
    userId: 5,
    characters: [{ characterId: 7, name: "Ivy", ownerId: 5, ownerName: "Anna" }],
    loading: false,
    loadError: null,
    selection: { kind: "character", characterId: 7 },
    selectedCharacter: { characterId: 7, name: "Ivy", ownerId: 5, ownerName: "Anna" },
    isOwnerOfSelected: true,
    select: vi.fn(),
    entries: [makeEntry({ id: 31, catalogItem: makeWeaponItem() })],
    entriesLoading: false,
    entriesError: null,
    mutationError: null,
    attunedCount: 0,
    catalog: [],
    loadCatalog: vi.fn().mockResolvedValue(undefined),
    addItem: vi.fn(),
    removeEntry: vi.fn(),
    moveToParty: vi.fn(),
    setAttunement: vi.fn(),
    ...overrides,
  };
}

function renderView() {
  return render(
    <MemoryRouter>
      <InventoryPlayerView campaignId={1} isOwner="0" />
    </MemoryRouter>,
  );
}

beforeEach(() => {
  vi.clearAllMocks();
});

describe("InventoryPlayerView", () => {
  it("auto-selects and shows own characters without a catalog entry", () => {
    vi.mocked(inventoryDataModule.useInventoryData).mockReturnValue(inventoryData());
    renderView();
    expect(inventoryDataModule.useInventoryData).toHaveBeenCalledWith(1, { autoSelectFirst: true });
    expect(screen.queryByRole("button", { name: "Item Catalog" })).not.toBeInTheDocument();
    expect(screen.getByText("0/3 attuned")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Attune" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Move to Party" })).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Remove" })).not.toBeInTheDocument();
  });

  it("explains that there is no character yet", () => {
    vi.mocked(inventoryDataModule.useInventoryData).mockReturnValue(
      inventoryData({ characters: [], selection: { kind: "party" }, selectedCharacter: null, isOwnerOfSelected: false, entries: [] }),
    );
    renderView();
    expect(screen.getByText("No character in this campaign yet.")).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "+ Add Item" })).not.toBeInTheDocument();
  });

  it("loads the catalog before opening the add modal", async () => {
    const data = inventoryData();
    vi.mocked(inventoryDataModule.useInventoryData).mockReturnValue(data);
    renderView();
    fireEvent.click(screen.getByRole("button", { name: "+ Add Item" }));
    await waitFor(() => expect(screen.getByText("Add Item to Inventory")).toBeInTheDocument());
    expect(data.loadCatalog).toHaveBeenCalled();
  });

  it("shows inventory load errors", () => {
    vi.mocked(inventoryDataModule.useInventoryData).mockReturnValue(
      inventoryData({ entriesError: "only the character's owner or the campaign's DM can view this inventory", entries: [] }),
    );
    renderView();
    expect(screen.getByText("only the character's owner or the campaign's DM can view this inventory")).toBeInTheDocument();
  });
});
