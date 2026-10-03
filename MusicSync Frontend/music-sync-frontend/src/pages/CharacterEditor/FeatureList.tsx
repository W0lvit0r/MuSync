import { useState } from "react";
import type { FeatureDTO } from "@/types/ClassesTypes";
import { featuresUpTo } from "./classTabUtils";
import ChoicePicker from "./ChoicePicker";
import type { PickContext } from "./editorFields";
import { isPickable } from "./picks";

// Read-only list of the features a character has at a level. Generic over
// where the features come from (class, subclass, species).
export default function FeatureList({
  features,
  upToLevel,
  pickContext,
}: {
  features: FeatureDTO[];
  upToLevel: number;
  pickContext?: PickContext;
}) {
  const [open, setOpen] = useState<Set<number>>(new Set());
  // A choice is shown only as its pick block: one that is not pickable (a
  // one-ability spellcasting choice) or not open (first class only,
  // multiclass only) is not shown at all.
  const hasPicker = (f: FeatureDTO) =>
    pickContext !== undefined && isPickable(f) && pickContext.open.some((c) => c.feature.id === f.id);
  const shown = featuresUpTo(features, upToLevel).filter(
    (f) => f.kind !== "SUBCLASS_SELECTION" && (f.kind !== "CHOICE" || hasPicker(f)),
  );
  if (shown.length === 0) return null;

  const toggle = (id: number) =>
    setOpen((prev) => {
      const next = new Set(prev);
      if (next.has(id)) next.delete(id);
      else next.add(id);
      return next;
    });

  return (
    <ul className="mt-2 space-y-1">
      {shown.map((f) => (
        <li key={f.id} className="text-sm text-[#EDEDED]">
          {f.kind === "CHOICE" && pickContext ? (
            <ChoicePicker choice={pickContext.open.find((c) => c.feature.id === f.id)!} context={pickContext} />
          ) : f.kind === "GRANTED" ? (
            <>
              <button
                type="button"
                aria-expanded={open.has(f.id)}
                onClick={() => toggle(f.id)}
                className="text-left hover:text-white"
              >
                {f.name} <span className="text-xs text-gray-500">Level {f.level}</span>
              </button>
              {open.has(f.id) && <p className="mt-1 whitespace-pre-wrap text-xs text-gray-400">{f.description}</p>}
            </>
          ) : (
            <span>{f.name}</span>
          )}
        </li>
      ))}
    </ul>
  );
}
