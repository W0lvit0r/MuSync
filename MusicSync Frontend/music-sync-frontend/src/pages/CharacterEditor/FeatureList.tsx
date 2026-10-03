import { useState } from "react";
import type { FeatureDTO } from "@/types/ClassesTypes";
import { featuresUpTo } from "./classTabUtils";
import ChoicePicker from "./ChoicePicker";
import type { PickContext } from "./editorFields";
import { isPickable, type OpenChoice } from "./picks";
import { isOneAbilitySpellcasting } from "./SpellPicker";

// The features a character has at a level, generic over where they come from
// (class, subclass, species). Granted features and choices without a pick
// block are plain rows (name, expandable description); a choice the player can
// pick is its pick block. Subclass selections and the one-ability spellcasting
// choice (the server fills it) are not shown.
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
  // A pickable choice that is not open is out of scope (first class only,
  // multiclass only): it is not shown at all.
  const openChoice = (f: FeatureDTO): OpenChoice | undefined =>
    f.kind === "CHOICE" && pickContext && isPickable(f)
      ? pickContext.open.find((c) => c.feature.id === f.id)
      : undefined;
  const shown = featuresUpTo(features, upToLevel).filter(
    (f) => f.kind !== "SUBCLASS_SELECTION"
      && !isOneAbilitySpellcasting(f)
      && !(pickContext && f.kind === "CHOICE" && isPickable(f) && !openChoice(f)),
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
      {shown.map((f) => {
        const choice = openChoice(f);
        return (
          <li key={f.id} className="text-sm text-[#EDEDED]">
            {choice && pickContext ? (
              <ChoicePicker choice={choice} context={pickContext} />
            ) : (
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
            )}
          </li>
        );
      })}
    </ul>
  );
}
