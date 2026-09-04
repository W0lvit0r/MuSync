import { useState } from "react";
import { InventoryItemDTO } from "@/types/InventoryTypes";

interface MoveToPartyControlProps {
  item: InventoryItemDTO;
  onMove: (catalogItemId: number, quantity: number) => Promise<unknown>;
}

export default function MoveToPartyControl({
  item,
  onMove,
}: MoveToPartyControlProps) {
  const [quantity, setQuantity] = useState(1);
  const [moving, setMoving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function handleClick() {
    setMoving(true);
    setError(null);
    try {
      await onMove(item.catalogItem.id, quantity);
    } catch (err) {
      console.error("Failed to move item to party:", err);
      setError("Failed.");
    } finally {
      setMoving(false);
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
        disabled={moving}
        className="text-xs text-gray-600 transition hover:text-indigo-400 disabled:opacity-40"
      >
        {error ?? "Move to Party"}
      </button>
    </div>
  );
}
