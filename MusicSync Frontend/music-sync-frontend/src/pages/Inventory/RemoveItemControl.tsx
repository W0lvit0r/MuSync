import { useState } from "react";
import { InventoryItemDTO } from "@/types/InventoryTypes";

interface RemoveItemControlProps {
  item: InventoryItemDTO;
  onRemove: (
    catalogItemId: number,
    inventoryItemId: number,
    quantity: number,
  ) => Promise<void>;
}

export default function RemoveItemControl({
  item,
  onRemove,
}: RemoveItemControlProps) {
  const [quantity, setQuantity] = useState(1);
  const [removing, setRemoving] = useState(false);

  async function handleClick() {
    setRemoving(true);
    try {
      await onRemove(item.catalogItem.id, item.id, quantity);
    } finally {
      setRemoving(false);
    }
  }

  return (
    <div className="flex items-center gap-2">
      <input
        type="number"
        min={1}
        max={item.quantity}
        value={quantity}
        onChange={(e) =>
          setQuantity(
            Math.min(item.quantity, Math.max(1, parseInt(e.target.value) || 1)),
          )
        }
        className="w-12 border border-[#2A2A2A] bg-[#111111] px-1 py-0.5 text-center text-xs text-[#EDEDED] focus:outline-none"
      />
      <button
        onClick={handleClick}
        disabled={removing}
        className="text-xs text-gray-600 transition hover:text-red-400 disabled:opacity-40"
      >
        Remove
      </button>
    </div>
  );
}
