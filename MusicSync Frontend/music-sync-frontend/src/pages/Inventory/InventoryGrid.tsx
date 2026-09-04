import { ReactNode } from "react";
import {
  ALL_CATEGORIES,
  ITEM_CATEGORY_LABELS,
  InventoryItemDTO,
  ItemCategory,
} from "@/types/InventoryTypes";

type FilterCategory = ItemCategory | "ALL";

interface InventoryGridProps {
  items: InventoryItemDTO[];
  filter: FilterCategory;
  onFilterChange: (filter: FilterCategory) => void;
  emptyMessage: string;
  renderRowAction?: (item: InventoryItemDTO) => ReactNode;
}

export default function InventoryGrid({
  items,
  filter,
  onFilterChange,
  emptyMessage,
  renderRowAction,
}: InventoryGridProps) {
  const filteredItems =
    filter === "ALL"
      ? items
      : items.filter((i) => i.catalogItem.category === filter);

  return (
    <div>
      <div className="flex flex-wrap gap-2 border-b border-[#1E1E1E] px-8 py-3">
        <button
          onClick={() => onFilterChange("ALL")}
          className={`px-3 py-1 text-sm tracking-wide transition ${
            filter === "ALL"
              ? "border border-[#3A3A3A] bg-[#1E1E1E] text-[#EDEDED]"
              : "border border-transparent text-gray-500 hover:text-gray-300"
          }`}
        >
          All
        </button>
        {ALL_CATEGORIES.map((cat) => (
          <button
            key={cat}
            onClick={() => onFilterChange(cat)}
            className={`px-3 py-1 text-sm tracking-wide transition ${
              filter === cat
                ? "border border-[#3A3A3A] bg-[#1E1E1E] text-[#EDEDED]"
                : "border border-transparent text-gray-500 hover:text-gray-300"
            }`}
          >
            {ITEM_CATEGORY_LABELS[cat]}
          </button>
        ))}
      </div>

      <div className="px-8 py-6">
        {filteredItems.length === 0 ? (
          <p className="text-sm text-gray-500">{emptyMessage}</p>
        ) : (
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4">
            {filteredItems.map((item) => (
              <div
                key={item.id}
                className="flex flex-col justify-between border border-[#1E1E1E] bg-[#111111] p-4 shadow-[inset_0_2px_4px_rgba(0,0,0,0.6)]"
              >
                <div>
                  <div className="mb-1 flex items-start justify-between gap-2">
                    <span className="text-sm font-medium tracking-wide text-[#EDEDED]">
                      {item.catalogItem.name}
                    </span>
                    <span className="shrink-0 text-xs text-gray-600">
                      {ITEM_CATEGORY_LABELS[item.catalogItem.category]}
                    </span>
                  </div>
                  {item.catalogItem.description && (
                    <p className="mb-2 text-xs leading-relaxed text-gray-500">
                      {item.catalogItem.description}
                    </p>
                  )}
                  <div className="flex gap-4 text-xs text-gray-600">
                    {item.catalogItem.rarity && (
                      <span>{item.catalogItem.rarity}</span>
                    )}
                    {item.catalogItem.weight != null && (
                      <span>{item.catalogItem.weight} lb</span>
                    )}
                  </div>
                </div>
                <div className="mt-3 flex items-center justify-between border-t border-[#1E1E1E] pt-3">
                  <span className="text-xs text-gray-500">
                    Qty: <span className="text-[#EDEDED]">{item.quantity}</span>
                  </span>
                  {renderRowAction?.(item)}
                </div>
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}
