import { useState } from "react";
import ModalShell from "@/pages/PotionCraft/ModalShell";
import {
  ALL_CATEGORIES,
  CreateCatalogItemRequestDTO,
  ITEM_CATEGORY_LABELS,
  ItemCategory,
} from "@/types/InventoryTypes";

interface CreateCatalogItemModalProps {
  onClose: () => void;
  onCreate: (dto: CreateCatalogItemRequestDTO) => Promise<void>;
}

export default function CreateCatalogItemModal({
  onClose,
  onCreate,
}: CreateCatalogItemModalProps) {
  const [name, setName] = useState("");
  const [description, setDescription] = useState("");
  const [category, setCategory] = useState<ItemCategory>(ALL_CATEGORIES[0]);
  const [rarity, setRarity] = useState("");
  const [weight, setWeight] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function handleSubmit() {
    if (!name.trim()) {
      setError("Name is required.");
      return;
    }
    setSubmitting(true);
    setError(null);
    try {
      await onCreate({
        name: name.trim(),
        description: description.trim() || undefined,
        category,
        rarity: rarity.trim() || undefined,
        weight: weight.trim() ? Number(weight) : undefined,
      });
      onClose();
    } catch (err) {
      console.error("Failed to create item:", err);
      setError("Failed to create item.");
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <ModalShell>
      <div className="flex items-center justify-between">
        <h2 className="text-lg tracking-wide text-[#EDEDED]">Create Item</h2>
        <button
          onClick={onClose}
          className="text-gray-500 transition hover:text-[#EDEDED]"
        >
          ✕
        </button>
      </div>

      <div className="mt-4 flex flex-col gap-3">
        <label className="text-xs tracking-wide text-gray-500">
          Name
          <input
            type="text"
            value={name}
            onChange={(e) => setName(e.target.value)}
            className="mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none"
          />
        </label>

        <label className="text-xs tracking-wide text-gray-500">
          Description
          <textarea
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            rows={2}
            className="mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none"
          />
        </label>

        <label className="text-xs tracking-wide text-gray-500">
          Category
          <select
            value={category}
            onChange={(e) => setCategory(e.target.value as ItemCategory)}
            className="mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED]"
          >
            {ALL_CATEGORIES.map((cat) => (
              <option key={cat} value={cat}>
                {ITEM_CATEGORY_LABELS[cat]}
              </option>
            ))}
          </select>
        </label>

        <div className="flex gap-3">
          <label className="flex-1 text-xs tracking-wide text-gray-500">
            Rarity
            <input
              type="text"
              value={rarity}
              onChange={(e) => setRarity(e.target.value)}
              placeholder="Common"
              className="mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none"
            />
          </label>
          <label className="flex-1 text-xs tracking-wide text-gray-500">
            Weight (lb)
            <input
              type="number"
              min={0}
              step="0.1"
              value={weight}
              onChange={(e) => setWeight(e.target.value)}
              className="mt-1 w-full border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm text-[#EDEDED] focus:outline-none"
            />
          </label>
        </div>
      </div>

      {error && <p className="mt-2 text-xs text-red-500">{error}</p>}

      <div className="mt-4 flex justify-end gap-3">
        <button
          onClick={onClose}
          className="border border-[#2A2A2A] bg-[#111111] px-4 py-2 text-sm text-gray-400 transition hover:bg-[#1A1A1A]"
        >
          Cancel
        </button>
        <button
          onClick={handleSubmit}
          disabled={submitting}
          className="border border-[#2A2A2A] bg-[#151515] px-4 py-2 text-sm text-[#EDEDED] transition hover:bg-[#1E1E1E] disabled:cursor-not-allowed disabled:opacity-40"
        >
          {submitting ? "Creating..." : "Create"}
        </button>
      </div>
    </ModalShell>
  );
}
