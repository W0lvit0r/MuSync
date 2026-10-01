import { useEffect, useState } from "react";
import { getProficiencyLabels } from "@/services/characterSheetService";
import { ProficiencyLabelsDTO } from "@/types/CharacterSheetTypes";

let cached: Promise<ProficiencyLabelsDTO> | null = null;

// Labels are static server data; one request per page load is enough. A
// failed request is forgotten so the next mount retries; until then callers
// see null and fall back to prettified constants.
export function useProficiencyLabels(): ProficiencyLabelsDTO | null {
  const [labels, setLabels] = useState<ProficiencyLabelsDTO | null>(null);
  useEffect(() => {
    let alive = true;
    cached ??= getProficiencyLabels();
    cached
      .then((l) => {
        if (alive) setLabels(l);
      })
      .catch(() => {
        cached = null;
      });
    return () => {
      alive = false;
    };
  }, []);
  return labels;
}
