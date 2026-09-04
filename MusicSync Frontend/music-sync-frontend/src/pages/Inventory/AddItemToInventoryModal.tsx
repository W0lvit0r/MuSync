import { useState } from "react";
import ModalShell from "@/pages/PotionCraft/ModalShell";
import {
  ALL_CATEGORIES,
  CatalogItemDTO,
  ITEM_CATEGORY_LABELS,
  ItemCategory,
} from "@/types/InventoryTypes";

type FilterCategory = ItemCategory | "ALL";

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
  const [filter, setFilter] = useState<FilterCategory>("ALL");
  const [selected, setSelected] = useState<CatalogItemDTO | null>(null);
  const [quantity, setQuantity] = useState(1);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const filteredCatalog =
    filter === "ALL" ? catalog : catalog.filter((c) => c.category === filter);

  async function handleAdd() {
    if (!selected) return;
    setSubmitting(true);
    setError(null);
    try {
      await onAdd(selected.id, quantity);
      onClose();
    } catch (err) {
      console.error("Failed to add item:", err);
      setError("Failed to add item.");
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <ModalShell>
      <div className="flex items-center justify-between">
        <h2 className="text-lg tracking-wide text-[#EDEDED]">
          Add Item to Inventory
        </h2>
        <button
          onClick={onClose}
          className="text-gray-500 transition hover:text-[#EDEDED]"
        >
          ✕
        </button>
      </div>

      <div className="mt-3 flex flex-wrap gap-2">
        <button
          onClick={() => setFilter("ALL")}
          className={`px-2 py-0.5 text-xs transition ${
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
            onClick={() => setFilter(cat)}
            className={`px-2 py-0.5 text-xs transition ${
              filter === cat
                ? "border border-[#3A3A3A] bg-[#1E1E1E] text-[#EDEDED]"
                : "border border-transparent text-gray-500 hover:text-gray-300"
            }`}
          >
            {ITEM_CATEGORY_LABELS[cat]}
          </button>
        ))}
      </div>

      <div className="mt-3 max-h-64 overflow-y-auto">
        {filteredCatalog.length === 0 ? (
          <p className="text-sm text-gray-500">No items available.</p>
        ) : (
          <div className="flex flex-col gap-2">
            {filteredCatalog.map((c) => (
              <button
                key={c.id}
                onClick={() => setSelected(c)}
                className={`flex items-start justify-between border p-3 text-left transition ${
                  selected?.id === c.id
                    ? "border-[#3A3A3A] bg-[#1E1E1E]"
                    : "border-[#1E1E1E] bg-[#111111] hover:bg-[#161616]"
                }`}
              >
                <div>
                  <p className="text-sm text-[#EDEDED]">{c.name}</p>
                  {c.description && (
                    <p className="mt-0.5 text-xs text-gray-500">
                      {c.description}
                    </p>
                  )}
                </div>
                <span className="ml-4 shrink-0 text-xs text-gray-600">
                  {ITEM_CATEGORY_LABELS[c.category]}
                </span>
              </button>
            ))}
          </div>
        )}
      </div>

      {error && <p className="mt-2 text-xs text-red-500">{error}</p>}

      <div className="mt-4 flex items-center justify-between border-t border-[#1E1E1E] pt-4">
        <div className="flex items-center gap-3">
          <label className="text-sm text-gray-400">Quantity</label>
          <input
            type="number"
            min={1}
            value={quantity}
            onChange={(e) =>
              setQuantity(Math.max(1, parseInt(e.target.value) || 1))
            }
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
