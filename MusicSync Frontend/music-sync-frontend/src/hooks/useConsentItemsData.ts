import { useCallback, useEffect, useState } from "react";
import {
  createConsentItem,
  deleteConsentItem,
  getConsentItems,
  getErrorMessage,
  renameConsentItem,
} from "@/services/consentSheetService";
import { ConsentItemDTO } from "@/types/ConsentSheetTypes";
import { loadAuthData } from "@/utils/storage";

export interface UseConsentItemsDataResult {
  items: ConsentItemDTO[];
  loading: boolean;
  error: string | null;
  actionError: string | null;
  clearActionError: () => void;
  // The three mutators resolve true on success and false on failure, leaving
  // the message in actionError. The DM-View uses the boolean to decide
  // whether to close its inline editor.
  addItem: (name: string) => Promise<boolean>;
  renameItem: (itemId: number, name: string) => Promise<boolean>;
  removeItem: (itemId: number) => Promise<boolean>;
}

export function useConsentItemsData(
  campaignId: number,
): UseConsentItemsDataResult {
  const [userId, setUserId] = useState<number | null>(null);
  const [items, setItems] = useState<ConsentItemDTO[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);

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
        const result = await getConsentItems(campaignId, auth.id);
        if (!cancelled) setItems(result);
      } catch (err) {
        console.error("Failed to load consent topics:", err);
        if (!cancelled) setError("Failed to load consent topics.");
      } finally {
        if (!cancelled) setLoading(false);
      }
    }

    init();

    return () => {
      cancelled = true;
    };
  }, [campaignId]);

  const clearActionError = useCallback(() => setActionError(null), []);

  const addItem = useCallback(
    async (name: string) => {
      if (userId === null) return false;
      const trimmed = name.trim();
      // Catch the blank here rather than round-tripping for a 400 the DM
      // would only have to read and retype.
      if (trimmed === "") {
        setActionError("A topic needs a name.");
        return false;
      }
      setActionError(null);
      try {
        const created = await createConsentItem(campaignId, userId, {
          name: trimmed,
        });
        setItems((prev) => [...prev, created]);
        return true;
      } catch (err) {
        console.error("Failed to add consent topic:", err);
        setActionError(getErrorMessage(err, "Failed to add the topic."));
        return false;
      }
    },
    [campaignId, userId],
  );

  const renameItem = useCallback(
    async (itemId: number, name: string) => {
      if (userId === null) return false;
      const trimmed = name.trim();
      if (trimmed === "") {
        setActionError("A topic needs a name.");
        return false;
      }
      // The endpoint is a full PATCH of name+description: an omitted
      // description clears it. Nothing in this story lets the DM edit a
      // description, so echo the current one back - otherwise renaming a
      // seeded topic would silently destroy the text players read.
      const existing = items.find((current) => current.id === itemId);
      if (!existing) {
        setActionError("That topic is no longer in this campaign.");
        return false;
      }
      setActionError(null);
      try {
        const updated = await renameConsentItem(campaignId, userId, itemId, {
          name: trimmed,
          description: existing.description,
        });
        setItems((prev) =>
          prev.map((current) => (current.id === itemId ? updated : current)),
        );
        return true;
      } catch (err) {
        console.error("Failed to rename consent topic:", err);
        setActionError(getErrorMessage(err, "Failed to rename the topic."));
        return false;
      }
    },
    [campaignId, userId, items],
  );

  const removeItem = useCallback(
    async (itemId: number) => {
      if (userId === null) return false;
      setActionError(null);
      try {
        await deleteConsentItem(campaignId, userId, itemId);
        setItems((prev) => prev.filter((current) => current.id !== itemId));
        return true;
      } catch (err) {
        console.error("Failed to delete consent topic:", err);
        setActionError(getErrorMessage(err, "Failed to delete the topic."));
        return false;
      }
    },
    [campaignId, userId],
  );

  return {
    items,
    loading,
    error,
    actionError,
    clearActionError,
    addItem,
    renameItem,
    removeItem,
  };
}
