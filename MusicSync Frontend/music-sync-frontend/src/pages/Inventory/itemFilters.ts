import {
  CatalogItemDTO,
  InventoryItemDTO,
  ItemCategory,
  ItemType,
  Rarity,
} from "@/types/InventoryTypes";

export interface ItemFilters {
  category: ItemCategory | "ALL";
  // Only applied while category is GENERAL_ITEM.
  itemType: ItemType | "ALL";
  rarity: Rarity | "ALL";
  search: string;
}

export const EMPTY_ITEM_FILTERS: ItemFilters = {
  category: "ALL",
  itemType: "ALL",
  rarity: "ALL",
  search: "",
};

export function matchesItemFilters(item: CatalogItemDTO, filters: ItemFilters): boolean {
  if (filters.category !== "ALL" && item.category !== filters.category) return false;
  if (
    filters.category === "GENERAL_ITEM" &&
    filters.itemType !== "ALL" &&
    item.itemType !== filters.itemType
  ) {
    return false;
  }
  if (filters.rarity !== "ALL" && item.rarity !== filters.rarity) return false;
  const query = filters.search.trim().toLowerCase();
  return !query || item.name.toLowerCase().includes(query);
}

export function compareByName(a: { name: string }, b: { name: string }): number {
  return a.name.localeCompare(b.name, undefined, { sensitivity: "base" });
}

// The catalog route has no guaranteed order, so lists are sorted here.
export function filterCatalog(items: CatalogItemDTO[], filters: ItemFilters): CatalogItemDTO[] {
  return items.filter((item) => matchesItemFilters(item, filters)).sort(compareByName);
}

export function filterEntries(
  entries: InventoryItemDTO[],
  filters: ItemFilters,
): InventoryItemDTO[] {
  return entries
    .filter((entry) => matchesItemFilters(entry.catalogItem, filters))
    .sort((a, b) => compareByName(a.catalogItem, b.catalogItem) || a.id - b.id);
}
