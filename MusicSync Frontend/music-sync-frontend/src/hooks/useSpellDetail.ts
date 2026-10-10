import { useCallback, useRef, useState } from "react";
import { getCatalogSpell } from "@/services/characterSheetService";
import type { SpellDTO } from "@/types/SpellsTypes";

export type SpellDetail = SpellDTO | "loading" | "error";

export interface SpellDetails {
  // undefined = never asked for.
  detail: (spellId: number) => SpellDetail | undefined;
  load: (spellId: number) => void;
}

// Character creation B3b (T14): the full text of the spells the editor's
// Spells tab expands. One request per spell per editor session -- the answer
// is kept here, above the tab, so switching tabs asks for nothing again. A
// failed request is not kept as an answer: `load` asks again.
export function useSpellDetail(campaignId: number, userId: number | null): SpellDetails {
  const [details, setDetails] = useState<Record<number, SpellDetail>>({});
  // Read synchronously, so two calls in one event send one request.
  const known = useRef<Record<number, SpellDetail>>({});

  const set = useCallback((spellId: number, value: SpellDetail) => {
    known.current = { ...known.current, [spellId]: value };
    setDetails(known.current);
  }, []);

  const load = useCallback((spellId: number) => {
    const current = known.current[spellId];
    if (current !== undefined && current !== "error") return;
    if (userId === null) {
      set(spellId, "error");
      return;
    }
    set(spellId, "loading");
    getCatalogSpell(campaignId, userId, spellId).then(
      (spell) => set(spellId, spell),
      () => set(spellId, "error"),
    );
  }, [campaignId, userId, set]);

  const detail = useCallback((spellId: number) => details[spellId], [details]);
  return { detail, load };
}
