import { useEffect, useState } from "react";
import { getPossibleSchedulingDates } from "@/services/schedulingService";
import { PossibleDateDTO } from "@/types/SchedulingTypes";

// Fetches the DM's possible session dates/times for the currently
// considered player set, re-calling whenever that selection changes
// (MUSYNC-71/72) — there's no live-update channel for this, per the
// contract, so it's plain fetch-on-change.
export function useSchedulingPossibleDates(
  campaignId: number,
  dmId: number | null,
  playerIds: number[],
) {
  const [possibleDates, setPossibleDates] = useState<PossibleDateDTO[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  // Order doesn't affect the result, only membership — key on a sorted
  // copy so re-selecting the same set in a different order (or a stable
  // array reference change) doesn't trigger a redundant re-fetch.
  const playerIdsKey = [...playerIds].sort((a, b) => a - b).join(",");

  useEffect(() => {
    if (dmId === null || Number.isNaN(campaignId)) return;

    let cancelled = false;
    setLoading(true);
    setError(null);

    getPossibleSchedulingDates(campaignId, dmId, playerIds)
      .then((result) => {
        if (!cancelled) setPossibleDates(result);
      })
      .catch((err) => {
        console.error("Failed to load possible session dates:", err);
        if (!cancelled) setError("Failed to load possible session dates.");
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });

    return () => {
      cancelled = true;
    };
  }, [campaignId, dmId, playerIdsKey]);

  return { possibleDates, loading, error };
}
