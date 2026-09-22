import { useCallback, useEffect, useState } from "react";
import { assignSpecies, getSpeciesEntries } from "@/services/speciesService";
import { getErrorMessage } from "@/services/classesService";
import { SpeciesEntryDTO } from "@/types/SpeciesTypes";
import { loadAuthData } from "@/utils/storage";

export interface UseSpeciesEntriesResult {
  entries: SpeciesEntryDTO[];
  loading: boolean;
  error: string | null;
  assign: (characterId: number, speciesId: number | null) => Promise<void>;
}

// Every character's species link in the campaign, for DM Space.
export function useSpeciesEntries(campaignId: number): UseSpeciesEntriesResult {
  const [dmUserId, setDmUserId] = useState<number | null>(null);
  const [entries, setEntries] = useState<SpeciesEntryDTO[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;
    async function load() {
      setLoading(true);
      setError(null);
      const auth = await loadAuthData();
      if (cancelled || !auth) {
        if (!cancelled) setLoading(false);
        return;
      }
      setDmUserId(auth.id);
      try {
        const result = await getSpeciesEntries(campaignId, auth.id);
        if (!cancelled) setEntries(result);
      } catch (err) {
        if (!cancelled) setError(getErrorMessage(err, "Failed to load characters."));
      } finally {
        if (!cancelled) setLoading(false);
      }
    }
    load();
    return () => {
      cancelled = true;
    };
  }, [campaignId]);

  const assign = useCallback(
    async (characterId: number, speciesId: number | null) => {
      if (dmUserId === null) return;
      try {
        const updated = await assignSpecies(campaignId, dmUserId, characterId, speciesId);
        setEntries((prev) => prev.map((e) => (e.characterId === updated.characterId ? updated : e)));
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to link species."));
      }
    },
    [campaignId, dmUserId],
  );

  return { entries, loading, error, assign };
}
