import { useEffect, useState } from "react";
import { getConsentSummary } from "@/services/consentSheetService";
import { ConsentTopicSummaryDTO } from "@/types/ConsentSheetTypes";
import { loadAuthData } from "@/utils/storage";

export function useConsentSummaryData(campaignId: number) {
  const [summary, setSummary] = useState<ConsentTopicSummaryDTO[]>([]);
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
      try {
        const result = await getConsentSummary(campaignId, auth.id);
        if (!cancelled) setSummary(result);
      } catch (err) {
        console.error("Failed to load consent summary:", err);
        if (!cancelled) setError("Failed to load consent summary.");
      } finally {
        if (!cancelled) setLoading(false);
      }
    }

    init();

    return () => {
      cancelled = true;
    };
  }, [campaignId]);

  return { summary, loading, error };
}
