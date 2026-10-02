import { useState } from "react";
import { getErrorMessage } from "@/services/characterSheetService";
import type { ImportAdjustmentRow } from "@/types/CharacterEditorTypes";
import { formatModifier } from "@/pages/CharacterSheet/abilitiesSavingThrowsUtils";

export function adjustmentLabel(row: ImportAdjustmentRow): string {
  return `${row.target} ${formatModifier(row.value)} (imported)`;
}

const PICK_NOTICE = "Numbers from the PDF may already include this choice.";

export interface AdjustmentListProps {
  adjustments: ImportAdjustmentRow[];
  // B7/P11: the open choices of an imported character may already be in its numbers.
  pickNotice: boolean;
  onRemove: (row: ImportAdjustmentRow) => Promise<void>;
}

// C8: an imported character's fixed "Imported adjustment" deltas. Deleting
// one is immediate (not part of the draft), so it asks first.
export default function AdjustmentList({ adjustments, pickNotice, onRemove }: AdjustmentListProps) {
  const [error, setError] = useState<string | null>(null);
  const [removing, setRemoving] = useState(false);

  if (adjustments.length === 0) {
    // An imported character without rows still gets the notice.
    return pickNotice ? <p className="px-8 pt-2 text-xs text-amber-400">{PICK_NOTICE}</p> : null;
  }

  async function remove(row: ImportAdjustmentRow) {
    if (!window.confirm(`Remove the imported adjustment "${adjustmentLabel(row)}"?`)) return;
    setRemoving(true);
    setError(null);
    try {
      await onRemove(row);
    } catch (err) {
      console.error("Failed to remove the adjustment:", err);
      setError(getErrorMessage(err, "Failed to remove the adjustment."));
    } finally {
      setRemoving(false);
    }
  }

  return (
    <section className="border-b border-[#1E1E1E] px-8 py-3">
      <h2 className="text-xs tracking-wide text-gray-500">Imported adjustments</h2>
      {pickNotice && (
        <p className="mt-1 text-xs text-amber-400">{PICK_NOTICE}</p>
      )}
      <ul className="mt-2 flex flex-wrap gap-2">
        {adjustments.map((row) => (
          <li
            key={`${row.kind}-${row.id}`}
            className="flex items-center gap-2 border border-[#2A2A2A] bg-[#111111] px-2 py-1 text-sm"
          >
            <span>{adjustmentLabel(row)}</span>
            <button
              aria-label={`Remove ${adjustmentLabel(row)}`}
              disabled={removing}
              onClick={() => remove(row)}
              className="text-gray-500 transition hover:text-[#EDEDED] disabled:opacity-40"
            >
              ✕
            </button>
          </li>
        ))}
      </ul>
      {error && <p className="mt-1 text-xs text-red-500">{error}</p>}
    </section>
  );
}
