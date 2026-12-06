import { useCallback, useEffect, useState } from "react";
import {
  getSchedulingStrikeouts,
  toggleSchedulingStrikeout,
} from "@/services/schedulingService";
import { loadAuthData } from "@/utils/storage";

// Shared DM strike-out list: the Player-View greys out struck-out days
// (MUSYNC-62) and the DM-View toggles them (MUSYNC-69) — the GET is open
// to any campaign member, only the toggle is DM-gated (enforced by the
// BE; call toggle only from the DM-View).
export function useSchedulingStrikeouts(campaignId: number) {
  const [userId, setUserId] = useState<number | null>(null);
  const [strikeouts, setStrikeouts] = useState<string[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (Number.isNaN(campaignId)) {
      setError("Invalid campaign.");
      setLoading(false);
      return;
    }

    let cancelled = false;

    async function init() {
      const auth = await loadAuthData();
      if (cancelled) return;
      if (!auth) {
        setError("Not logged in.");
        setLoading(false);
        return;
      }
      setUserId(auth.id);
      try {
        const result = await getSchedulingStrikeouts(campaignId, auth.id);
        if (!cancelled) setStrikeouts(result);
      } catch (err) {
        console.error("Failed to load struck-out days:", err);
        if (!cancelled) setError("Failed to load struck-out days.");
      } finally {
        if (!cancelled) setLoading(false);
      }
    }

    init();

    return () => {
      cancelled = true;
    };
  }, [campaignId]);

  const isStruckOut = useCallback(
    (date: string) => strikeouts.includes(date),
    [strikeouts],
  );

  const toggle = useCallback(
    async (date: string) => {
      if (userId === null) return;
      try {
        const refreshed = await toggleSchedulingStrikeout(
          campaignId,
          userId,
          date,
        );
        setStrikeouts(refreshed);
      } catch (err) {
        console.error("Failed to toggle strike-out:", err);
        setError("Failed to update struck-out days.");
      }
    },
    [campaignId, userId],
  );

  return { strikeouts, loading, error, isStruckOut, toggle };
}
