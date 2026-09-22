import { useCallback, useEffect, useState } from "react";
import {
  assignClassEntry,
  assignClassEntrySubclass,
  getClassEntries,
  getErrorMessage,
} from "@/services/classesService";
import { ClassEntryDTO } from "@/types/ClassesTypes";
import { loadAuthData } from "@/utils/storage";

export interface UseClassEntriesResult {
  entries: ClassEntryDTO[];
  loading: boolean;
  error: string | null;
  assign: (entryId: number, classId: number) => Promise<void>;
  assignSubclass: (entryId: number, subclassId: number | null) => Promise<void>;
}

// Every character class entry in the campaign, for DM Space's assignment
// panel. DM-only on the backend.
export function useClassEntries(campaignId: number): UseClassEntriesResult {
  const [dmUserId, setDmUserId] = useState<number | null>(null);
  const [entries, setEntries] = useState<ClassEntryDTO[]>([]);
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
        const result = await getClassEntries(campaignId, auth.id);
        if (cancelled) return;
        setEntries(result);
      } catch (err) {
        if (cancelled) return;
        console.error("Failed to load class entries:", err);
        setError(getErrorMessage(err, "Failed to load class entries."));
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
    async (entryId: number, classId: number) => {
      if (dmUserId === null) return;
      try {
        const updated = await assignClassEntry(campaignId, dmUserId, entryId, classId);
        setEntries((prev) => prev.map((e) => (e.entryId === updated.entryId ? updated : e)));
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to assign class."));
      }
    },
    [campaignId, dmUserId],
  );

  const assignSubclass = useCallback(
    async (entryId: number, subclassId: number | null) => {
      if (dmUserId === null) return;
      try {
        const updated = await assignClassEntrySubclass(campaignId, dmUserId, entryId, subclassId);
        setEntries((prev) => prev.map((e) => (e.entryId === updated.entryId ? updated : e)));
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to assign subclass."));
      }
    },
    [campaignId, dmUserId],
  );

  return { entries, loading, error, assign, assignSubclass };
}
