import { useState } from "react";
import { cn } from "@/lib/utils";
import { InventoryItemDTO } from "@/types/InventoryTypes";

interface EntryQuantityControlProps {
  entry: InventoryItemDTO;
  label: string;
  tone: "danger" | "accent";
  onSubmit: (entryId: number, quantity: number) => Promise<void>;
}

// "Remove" / "Move to Party" for one entry. Errors are shown by the grid.
export default function EntryQuantityControl({
  entry,
  label,
  tone,
  onSubmit,
}: EntryQuantityControlProps) {
  const [quantity, setQuantity] = useState(1);
  const [busy, setBusy] = useState(false);
  // A copy of an attunable item always holds exactly one piece.
  const isCopy = entry.catalogItem.isAttunable;

  async function handleClick() {
    setBusy(true);
    try {
      await onSubmit(entry.id, isCopy ? 1 : Math.min(quantity, entry.quantity));
      setQuantity(1);
    } catch {
      // Surfaced by the grid's error line.
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="flex items-center gap-2">
      {!isCopy && (
        <input
          type="number"
          aria-label={`${label} quantity`}
          min={1}
          max={entry.quantity}
          value={quantity}
          onChange={(e) =>
            setQuantity(Math.min(entry.quantity, Math.max(1, parseInt(e.target.value) || 1)))
          }
          className="w-12 border border-[#2A2A2A] bg-[#111111] px-1 py-0.5 text-center text-xs text-[#EDEDED] focus:outline-none"
        />
      )}
      <button
        onClick={handleClick}
        disabled={busy}
        className={cn(
          "text-xs text-gray-600 transition disabled:opacity-40",
          tone === "danger" ? "hover:text-red-400" : "hover:text-indigo-400",
        )}
      >
        {label}
      </button>
    </div>
  );
}
