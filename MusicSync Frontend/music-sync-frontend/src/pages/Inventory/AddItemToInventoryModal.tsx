import { useState } from "react";
import { cn } from "@/lib/utils";
import ModalShell from "@/pages/PotionCraft/ModalShell";
import { CatalogItemDTO, MAX_ATTUNABLE_COPIES_PER_ADD } from "@/types/InventoryTypes";
import { RarityBadge } from "./ItemBadges";
import ItemFilterBar from "./ItemFilterBar";
import { EMPTY_ITEM_FILTERS, filterCatalog } from "./itemFilters";
import { itemKindLabel } from "./itemFormat";

interface AddItemToInventoryModalProps {
  catalog: CatalogItemDTO[];
  onClose: () => void;
  onAdd: (catalogItemId: number, quantity: number) => Promise<void>;
}

export default function AddItemToInventoryModal({
  catalog,
  onClose,
  onAdd,
}: AddItemToInventoryModalProps) {
  const [filters, setFilters] = useState(EMPTY_ITEM_FILTERS);
  const [selected, setSelected] = useState<CatalogItemDTO | null>(null);
  const [quantity, setQuantity] = useState(1);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const visible = filterCatalog(catalog, filters);
  const maxQuantity = selected?.isAttunable ? MAX_ATTUNABLE_COPIES_PER_ADD : undefined;

  function clamp(value: number, item: CatalogItemDTO | null): number {
    const atLeastOne = Math.max(1, value);
    return item?.isAttunable ? Math.min(MAX_ATTUNABLE_COPIES_PER_ADD, atLeastOne) : atLeastOne;
  }

  function selectItem(item: CatalogItemDTO) {
    setSelected(item);
    setQuantity((q) => clamp(q, item));
  }

  async function handleAdd() {
    if (!selected) return;
    setSubmitting(true);
    setError(null);
    try {
      await onAdd(selected.id, quantity);
      onClose();
    } catch (err) {
      setError((err as Error).message);
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <ModalShell wide>
      <div className="flex items-center justify-between">
        <h2 className="text-lg tracking-wide text-[#EDEDED]">Add Item to Inventory</h2>
        <button
          aria-label="Close"
          onClick={onClose}
          className="text-gray-500 transition hover:text-[#EDEDED]"
        >
          ✕
        </button>
      </div>

      <div className="mt-3">
        <ItemFilterBar filters={filters} onChange={setFilters} showSearch />
      </div>

      <div className="mt-3 max-h-72 overflow-y-auto">
        {visible.length === 0 ? (
          <p className="text-sm text-gray-500">No items available.</p>
        ) : (
          <div className="flex flex-col gap-2">
            {visible.map((item) => (
              <button
                key={item.id}
                onClick={() => selectItem(item)}
                className={cn(
                  "flex items-start justify-between gap-3 border p-3 text-left transition",
                  selected?.id === item.id
                    ? "border-[#3A3A3A] bg-[#1E1E1E]"
                    : "border-[#1E1E1E] bg-[#111111] hover:bg-[#161616]",
                )}
              >
                <div>
                  <p className="text-sm text-[#EDEDED]">{item.name}</p>
                  <p className="mt-0.5 text-xs text-gray-600">{itemKindLabel(item)}</p>
                </div>
                <RarityBadge rarity={item.rarity} />
              </button>
            ))}
          </div>
        )}
      </div>

      {selected?.isAttunable && (
        <p className="mt-2 text-xs text-gray-500">
          Attunable items are added as separate copies (max 20 at once).
        </p>
      )}
      {error && <p className="mt-2 text-xs text-red-500">{error}</p>}

      <div className="mt-4 flex items-center justify-between border-t border-[#1E1E1E] pt-4">
        <div className="flex items-center gap-3">
          <label htmlFor="add-item-quantity" className="text-sm text-gray-400">
            Quantity
          </label>
          <input
            id="add-item-quantity"
            type="number"
            min={1}
            max={maxQuantity}
            value={quantity}
            onChange={(e) => setQuantity(clamp(parseInt(e.target.value) || 1, selected))}
            className="w-16 border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-center text-sm text-[#EDEDED] focus:outline-none"
          />
        </div>
        <div className="flex gap-3">
          <button
            onClick={onClose}
            className="border border-[#2A2A2A] bg-[#111111] px-4 py-2 text-sm text-gray-400 transition hover:bg-[#1A1A1A]"
          >
            Cancel
          </button>
          <button
            onClick={handleAdd}
            disabled={!selected || submitting}
            className="border border-[#2A2A2A] bg-[#151515] px-4 py-2 text-sm text-[#EDEDED] transition hover:bg-[#1E1E1E] disabled:cursor-not-allowed disabled:opacity-40"
          >
            {submitting ? "Adding..." : "Add"}
          </button>
        </div>
      </div>
    </ModalShell>
  );
}
