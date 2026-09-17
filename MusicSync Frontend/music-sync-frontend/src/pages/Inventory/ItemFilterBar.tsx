import { ReactNode } from "react";
import { cn } from "@/lib/utils";
import {
  ITEM_CATEGORIES,
  ITEM_CATEGORY_LABELS,
  ITEM_TYPE_LABELS,
  ITEM_TYPES,
  RARITIES,
  RARITY_LABELS,
} from "@/types/InventoryTypes";
import { ItemFilters } from "./itemFilters";

interface ItemFilterBarProps {
  filters: ItemFilters;
  onChange: (filters: ItemFilters) => void;
  showSearch?: boolean;
}

export default function ItemFilterBar({ filters, onChange, showSearch = false }: ItemFilterBarProps) {
  return (
    <div className="flex flex-col gap-2">
      <div className="flex flex-wrap items-center gap-2">
        <div role="group" aria-label="Category" className="flex flex-wrap gap-2">
          <Chip
            active={filters.category === "ALL"}
            onClick={() => onChange({ ...filters, category: "ALL", itemType: "ALL" })}
          >
            All
          </Chip>
          {ITEM_CATEGORIES.map((category) => (
            <Chip
              key={category}
              active={filters.category === category}
              onClick={() => onChange({ ...filters, category, itemType: "ALL" })}
            >
              {ITEM_CATEGORY_LABELS[category]}
            </Chip>
          ))}
        </div>
        <select
          aria-label="Rarity"
          value={filters.rarity}
          onChange={(e) =>
            onChange({ ...filters, rarity: e.target.value as ItemFilters["rarity"] })
          }
          className="border border-[#2A2A2A] bg-[#111111] px-2 py-0.5 text-xs text-[#EDEDED]"
        >
          <option value="ALL">Any rarity</option>
          {RARITIES.map((rarity) => (
            <option key={rarity} value={rarity}>
              {RARITY_LABELS[rarity]}
            </option>
          ))}
        </select>
        {showSearch && (
          <input
            type="search"
            aria-label="Search items"
            placeholder="Search items…"
            value={filters.search}
            onChange={(e) => onChange({ ...filters, search: e.target.value })}
            className="min-w-0 flex-1 border border-[#2A2A2A] bg-[#111111] px-2 py-0.5 text-xs text-[#EDEDED] focus:outline-none"
          />
        )}
      </div>
      {filters.category === "GENERAL_ITEM" && (
        <div role="group" aria-label="Item type" className="flex flex-wrap gap-2">
          <Chip
            active={filters.itemType === "ALL"}
            onClick={() => onChange({ ...filters, itemType: "ALL" })}
          >
            All types
          </Chip>
          {ITEM_TYPES.map((itemType) => (
            <Chip
              key={itemType}
              active={filters.itemType === itemType}
              onClick={() => onChange({ ...filters, itemType })}
            >
              {ITEM_TYPE_LABELS[itemType]}
            </Chip>
          ))}
        </div>
      )}
    </div>
  );
}

interface ChipProps {
  active: boolean;
  onClick: () => void;
  children: ReactNode;
}

function Chip({ active, onClick, children }: ChipProps) {
  return (
    <button
      type="button"
      aria-pressed={active}
      onClick={onClick}
      className={cn(
        "px-2 py-0.5 text-xs tracking-wide transition",
        active
          ? "border border-[#3A3A3A] bg-[#1E1E1E] text-[#EDEDED]"
          : "border border-transparent text-gray-500 hover:text-gray-300",
      )}
    >
      {children}
    </button>
  );
}
