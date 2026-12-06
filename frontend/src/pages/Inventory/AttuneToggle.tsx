import { useState } from "react";
import { cn } from "@/lib/utils";
import { InventoryItemDTO, MAX_ATTUNED_ITEMS } from "@/types/InventoryTypes";

interface AttuneToggleProps {
  entry: InventoryItemDTO;
  attunedCount: number;
  onChange: (entryId: number, attuned: boolean) => Promise<void>;
}

export default function AttuneToggle({ entry, attunedCount, onChange }: AttuneToggleProps) {
  const [busy, setBusy] = useState(false);
  // Unattuning always works; attuning needs a free slot.
  const atLimit = !entry.attuned && attunedCount >= MAX_ATTUNED_ITEMS;

  async function toggle() {
    setBusy(true);
    try {
      await onChange(entry.id, !entry.attuned);
    } catch {
      // The grid shows the error (e.g. the 409 when another tab took the slot).
    } finally {
      setBusy(false);
    }
  }

  return (
    <button
      type="button"
      aria-pressed={entry.attuned}
      disabled={busy || atLimit}
      title={atLimit ? `Already attuned to ${MAX_ATTUNED_ITEMS} items` : undefined}
      onClick={toggle}
      className={cn(
        "border px-2 py-0.5 text-xs transition disabled:cursor-not-allowed disabled:opacity-40",
        entry.attuned
          ? "border-amber-700 text-amber-400"
          : "border-[#2A2A2A] text-gray-400 hover:text-[#EDEDED]",
      )}
    >
      {entry.attuned ? "Attuned" : "Attune"}
    </button>
  );
}
