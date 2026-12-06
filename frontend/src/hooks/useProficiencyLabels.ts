import { useEffect, useState } from "react";
import { getProficiencyLabels } from "@/services/characterSheetService";
import { ProficiencyLabelsDTO } from "@/types/CharacterSheetTypes";

let cached: Promise<ProficiencyLabelsDTO> | null = null;

export interface ProficiencyLabelsState {
  labels: ProficiencyLabelsDTO | null;
  failed: boolean;
}

// Labels are static server data; one request per page load is enough. A
// failed request is forgotten so the next mount retries; until then callers
// see null labels (and failed = true) and fall back to prettified constants.
export function useProficiencyLabels(): ProficiencyLabelsState {
  const [state, setState] = useState<ProficiencyLabelsState>({ labels: null, failed: false });
  useEffect(() => {
    let alive = true;
    const p = (cached ??= getProficiencyLabels());
    p.then((labels) => {
      if (alive) setState({ labels, failed: false });
    }).catch(() => {
      if (cached === p) cached = null;
      if (alive) setState({ labels: null, failed: true });
    });
    return () => {
      alive = false;
    };
  }, []);
  return state;
}
