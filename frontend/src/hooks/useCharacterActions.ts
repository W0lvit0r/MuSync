import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { getErrorMessage } from "@/services/classesService";
import {
  getCharacterActions,
  getCharacterInventory,
} from "@/services/inventoryService";
import { CharacterActionDTO, InventoryItemDTO } from "@/types/InventoryTypes";
import { loadAuthData } from "@/utils/storage";

// The character's item actions (route 18). The inventory is loaded alongside
// because versatile damage and throwing range only live on the item.
export function useCharacterActions(campaignId: number, characterId: number) {
  const [actions, setActions] = useState<CharacterActionDTO[]>([]);
  const [entries, setEntries] = useState<InventoryItemDTO[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const requestId = useRef(0);

  const reload = useCallback(async () => {
    const id = ++requestId.current;
    setLoading(true);
    setError(null);
    try {
      const auth = await loadAuthData();
      if (!auth) throw new Error("Not logged in.");
      const [actionList, inventory] = await Promise.all([
        getCharacterActions(campaignId, auth.id, characterId),
        getCharacterInventory(campaignId, auth.id, characterId),
      ]);
      if (id !== requestId.current) return;
      setActions(actionList);
      setEntries(inventory);
    } catch (err) {
      if (id !== requestId.current) return;
      console.error("Failed to load character actions:", err);
      setError(getErrorMessage(err, "Failed to load actions."));
    } finally {
      if (id === requestId.current) setLoading(false);
    }
  }, [campaignId, characterId]);

  useEffect(() => {
    reload();
    return () => {
      // Drop whatever is still in flight once the character changes/unmounts.
      requestId.current++;
    };
  }, [reload]);

  const entriesById = useMemo(
    () => new Map(entries.map((e) => [e.id, e])),
    [entries],
  );

  return { actions, entriesById, loading, error, reload };
}
