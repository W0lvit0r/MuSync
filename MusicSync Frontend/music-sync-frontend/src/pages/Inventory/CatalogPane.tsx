import { ReactNode, useState } from "react";
import { cn } from "@/lib/utils";
import { CatalogItemDTO, isGlobalItem } from "@/types/InventoryTypes";
import { RarityBadge, SourceBadge } from "./ItemBadges";
import ItemFilterBar from "./ItemFilterBar";
import { EMPTY_ITEM_FILTERS, filterCatalog } from "./itemFilters";

interface CatalogPaneProps {
  catalog: CatalogItemDTO[];
  loading: boolean;
  error: string | null;
  selectedItemId: number | null;
  onSelect: (itemId: number) => void;
  detail: ReactNode;
}

export default function CatalogPane({
  catalog,
  loading,
  error,
  selectedItemId,
  onSelect,
  detail,
}: CatalogPaneProps) {
  const [filters, setFilters] = useState(EMPTY_ITEM_FILTERS);
  const visible = filterCatalog(catalog, filters);

  return (
    <div className="flex flex-1">
      <div className="w-80 shrink-0 border-r border-[#1E1E1E]">
        <div className="border-b border-[#1E1E1E] p-3">
          <ItemFilterBar filters={filters} onChange={setFilters} showSearch />
        </div>
        {loading ? (
          <p className="p-4 text-sm text-gray-500">Loading catalog...</p>
        ) : error ? (
          <p className="p-4 text-sm text-red-500">{error}</p>
        ) : visible.length === 0 ? (
          <p className="p-4 text-sm text-gray-500">No items match.</p>
        ) : (
          <ul aria-label="Item catalog">
            {visible.map((item) => {
              const selected = item.id === selectedItemId;
              return (
                <li key={item.id}>
                  <button
                    onClick={() => onSelect(item.id)}
                    aria-current={selected ? "true" : undefined}
                    className={cn(
                      "flex w-full items-center gap-2 px-4 py-2 text-left text-sm transition",
                      selected
                        ? "bg-[#1E1E1E] text-[#EDEDED]"
                        : "text-gray-400 hover:bg-[#161616] hover:text-gray-300",
                    )}
                  >
                    <span className="flex-1 truncate">{item.name}</span>
                    <RarityBadge rarity={item.rarity} />
                    <SourceBadge global={isGlobalItem(item)} />
                  </button>
                </li>
              );
            })}
          </ul>
        )}
      </div>
      <div className="flex-1">
        {detail ?? (
          <p className="px-8 py-6 text-sm text-gray-500">Select an item to see its details.</p>
        )}
      </div>
    </div>
  );
}
