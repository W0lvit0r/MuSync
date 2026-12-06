import { useEffect, useState } from "react";
import { getSchedulingSheet } from "@/services/schedulingService";
import { DayColor, DayColorDTO } from "@/types/SchedulingTypes";

export type DayColorCounts = Record<DayColor, number>;

// Optional: use this player's live, not-yet-saved day colors instead of
// fetching their (possibly stale) saved sheet — for the current user
// editing their own calendar.
interface LiveOwnColors {
  userId: number;
  dayColors: DayColorDTO[];
}

function tally(counts: Record<string, DayColorCounts>, colors: DayColorDTO[]) {
  for (const entry of colors) {
    const bucket = (counts[entry.date] ??= { GREEN: 0, YELLOW: 0, RED: 0 });
    bucket[entry.color]++;
  }
}

// Aggregates day-color picks across a set of players into per-date
// GREEN/YELLOW/RED counts. The scheduling-sheet GET has no self/DM
// restriction (same as the strike-outs GET), so each *other* player's
// sheet is fetched directly and cached by id — same chatty-per-player
// pattern as PotionCraft's Brew-Together panel.
export function useSchedulingDayColorCounts(
  campaignId: number,
  playerIds: number[],
  liveOwnColors?: LiveOwnColors,
) {
  const [byPlayer, setByPlayer] = useState<Record<number, DayColorDTO[]>>({});
  const [loading, setLoading] = useState(false);

  const idsToFetch = playerIds.filter(
    (id) => id !== liveOwnColors?.userId && !(id in byPlayer),
  );
  const idsToFetchKey = idsToFetch.slice().sort((a, b) => a - b).join(",");

  useEffect(() => {
    if (Number.isNaN(campaignId) || idsToFetch.length === 0) return;

    let cancelled = false;
    setLoading(true);
    Promise.all(
      idsToFetch.map((id) =>
        getSchedulingSheet(campaignId, id).then(
          (sheet) => [id, sheet.dayColors] as const,
        ),
      ),
    )
      .then((entries) => {
        if (cancelled) return;
        setByPlayer((prev) => {
          const next = { ...prev };
          for (const [id, colors] of entries) next[id] = colors;
          return next;
        });
      })
      .catch((err) => {
        console.error("Failed to load players' day colors:", err);
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });

    return () => {
      cancelled = true;
    };
    // idsToFetchKey captures the actual dependency (which ids still need
    // fetching); idsToFetch itself is a fresh array every render.
  }, [campaignId, idsToFetchKey]);

  const counts: Record<string, DayColorCounts> = {};
  for (const id of playerIds) {
    if (liveOwnColors && id === liveOwnColors.userId) {
      tally(counts, liveOwnColors.dayColors);
    } else if (byPlayer[id]) {
      tally(counts, byPlayer[id]);
    }
  }

  return { counts, loading };
}
