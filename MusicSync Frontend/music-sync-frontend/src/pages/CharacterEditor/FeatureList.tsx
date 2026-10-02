import { useState } from "react";
import type { FeatureDTO } from "@/types/ClassesTypes";
import { featuresUpTo } from "./classTabUtils";

// Read-only list of the features a character has at a level. Generic over
// where the features come from (class, subclass, species).
export default function FeatureList({ features, upToLevel }: { features: FeatureDTO[]; upToLevel: number }) {
  const [open, setOpen] = useState<Set<number>>(new Set());
  const shown = featuresUpTo(features, upToLevel).filter((f) => f.kind !== "SUBCLASS_SELECTION");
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
          {f.kind === "GRANTED" ? (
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
            <>
              <span>{f.name}</span>{" "}
              <span className="text-xs text-gray-500">choice — available in a later update</span>
            </>
          )}
        </li>
      ))}
    </ul>
  );
}
