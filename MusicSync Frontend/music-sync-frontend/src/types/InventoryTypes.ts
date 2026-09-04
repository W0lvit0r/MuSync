export type ItemCategory =
  | "GEAR"
  | "MAGIC_ITEMS"
  | "SPELLSCROLLS"
  | "INGREDIENTS"
  | "MISC";

export const ITEM_CATEGORY_LABELS: Record<ItemCategory, string> = {
  GEAR: "Gear",
  MAGIC_ITEMS: "Magic Items",
  SPELLSCROLLS: "Spellscrolls",
  INGREDIENTS: "Ingredients",
  MISC: "Misc",
};

export const ALL_CATEGORIES: ItemCategory[] = [
  "GEAR",
  "MAGIC_ITEMS",
  "SPELLSCROLLS",
  "INGREDIENTS",
  "MISC",
];

// userId 0 on an InventoryItemDTO (or as a targetUserId route param) means
// the campaign's shared Party Inventory, not a specific player. Never a
// real user id — Postgres IDENTITY columns start at 1.
export const PARTY_USER_ID = 0;

export interface CatalogItemDTO {
  id: number;
  name: string;
  description?: string;
  category: ItemCategory;
  rarity?: string;
  weight?: number;
  // null/undefined = global item, visible to every campaign. Set = private
  // homebrew, visible only to that campaign.
  campaignId?: number | null;
}

export interface InventoryItemDTO {
  id: number;
  campaignId: number;
  userId: number;
  catalogItem: CatalogItemDTO;
  quantity: number;
}

export interface AddInventoryItemRequestDTO {
  catalogItemId: number;
  quantity: number;
}

export interface RemoveInventoryItemRequestDTO {
  catalogItemId: number;
  quantity: number;
}

export interface MoveToPartyRequestDTO {
  quantity: number;
}

export interface CreateCatalogItemRequestDTO {
  name: string;
  description?: string;
  category: ItemCategory;
  rarity?: string;
  weight?: number;
}
