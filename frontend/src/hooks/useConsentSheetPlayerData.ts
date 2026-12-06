import { useCallback, useEffect, useState } from "react";
import {
  getConsentSheet,
  saveConsentSheet,
} from "@/services/consentSheetService";
import { ConsentColor, ConsentSheetEntryDTO } from "@/types/ConsentSheetTypes";
import { loadAuthData } from "@/utils/storage";

export function useConsentSheetPlayerData(campaignId: number) {
  const [userId, setUserId] = useState<number | null>(null);
  const [entries, setEntries] = useState<ConsentSheetEntryDTO[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);
  const [saveError, setSaveError] = useState<string | null>(null);
  const [saveSuccess, setSaveSuccess] = useState(false);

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
        const result = await getConsentSheet(campaignId, auth.id);
        if (!cancelled) setEntries(result);
      } catch (err) {
        console.error("Failed to load consent sheet:", err);
        if (!cancelled) setError("Failed to load consent sheet.");
      } finally {
        if (!cancelled) setLoading(false);
      }
    }

    init();

    return () => {
      cancelled = true;
    };
  }, [campaignId]);

  function selectColor(topicId: number, color: ConsentColor) {
    setSaveSuccess(false);
    setEntries((prev) =>
      prev.map((entry) =>
        entry.topicId === topicId ? { ...entry, color } : entry,
      ),
    );
  }

  const save = useCallback(async () => {
    if (userId === null) return;
    setSaving(true);
    setSaveError(null);
    setSaveSuccess(false);
    try {
      const selections = entries
        .filter((entry) => entry.color !== null)
        .map((entry) => ({
          topicId: entry.topicId,
          color: entry.color as ConsentColor,
        }));
      const refreshed = await saveConsentSheet(campaignId, userId, {
        selections,
      });
      // Keep the user's in-progress selections if the save failed; on
      // success sync to the server's authoritative, full sheet.
      setEntries(refreshed);
      setSaveSuccess(true);
    } catch (err) {
      console.error("Failed to save consent sheet:", err);
      setSaveError(
        "Failed to save. Your selections have not been lost — try again.",
      );
    } finally {
      setSaving(false);
    }
  }, [campaignId, userId, entries]);

  return {
    entries,
    loading,
    error,
    saving,
    saveError,
    saveSuccess,
    selectColor,
    save,
  };
}
