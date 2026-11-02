import { useState } from "react";
import type { BackgroundFeatureDTO } from "@/types/CharacterSheetTypes";

// Part C2: the linked background's granted parts and picked options, read-only;
// each name expands to its text. No block without features.
export default function BackgroundFeaturesSection({ features }: { features: BackgroundFeatureDTO[] }) {
  const [open, setOpen] = useState<Set<number>>(new Set());
  if (features.length === 0) return null;

  const toggle = (index: number) =>
    setOpen((prev) => {
      const next = new Set(prev);
      if (next.has(index)) next.delete(index);
      else next.add(index);
      return next;
    });

  return (
    <div className="w-full max-w-2xl">
      <h3 className="mb-2 text-sm tracking-wide text-gray-400">Background features</h3>
      <ul data-testid="background-features" className="flex flex-col gap-1 text-sm">
        {features.map((feature, index) => (
          <li key={`${index}-${feature.name}`}>
            <button
              type="button"
              aria-expanded={open.has(index)}
              onClick={() => toggle(index)}
              className="text-left hover:text-white"
            >
              {feature.name}
            </button>
            {open.has(index) && (
              <p className="mt-1 whitespace-pre-wrap text-xs text-gray-400">{feature.description}</p>
            )}
          </li>
        ))}
      </ul>
    </div>
  );
}
