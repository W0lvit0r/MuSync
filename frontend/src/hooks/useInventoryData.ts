import { useCallback, useEffect, useRef, useState } from "react";
import { getErrorMessage } from "@/services/classesService";
import {
  addInventoryItem,
  getCatalog,
  getCharacterInventory,
  getInventoryCharacters,
  getPartyInventory,
  moveEntryToParty,
  removeInventoryEntry,
  setEntryAttunement,
} from "@/services/inventoryService";
import {
  CatalogItemDTO,
  countAttuned,
  InventoryCharacterDTO,
  InventoryItemDTO,
  InventorySelection,
} from "@/types/InventoryTypes";
import { loadAuthData } from "@/utils/storage";

export interface UseInventoryDataOptions {
  // Players land on their first character (or the party if they have none);
  // the DM starts with nothing selected.
  autoSelectFirst: boolean;
}

export function useInventoryData(
  campaignId: number,
  { autoSelectFirst }: UseInventoryDataOptions,
) {
  const [userId, setUserId] = useState<number | null>(null);
  const [characters, setCharacters] = useState<InventoryCharacterDTO[]>([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [selection, setSelection] = useState<InventorySelection | null>(null);
  const [entries, setEntries] = useState<InventoryItemDTO[]>([]);
  const [entriesLoading, setEntriesLoading] = useState(false);
  const [entriesError, setEntriesError] = useState<string | null>(null);
  const [mutationError, setMutationError] = useState<string | null>(null);
  const [catalog, setCatalog] = useState<CatalogItemDTO[]>([]);
  // Bumped on every selection change; responses for an older selection are dropped.
  const requestId = useRef(0);

  const loadEntries = useCallback(
    async (uid: number, next: InventorySelection) => {
      const id = ++requestId.current;
      setEntries([]);
      setEntriesError(null);
      setMutationError(null);
      if (next.kind === "catalog") {
        setEntriesLoading(false);
        return;
      }
      setEntriesLoading(true);
      try {
        const result =
          next.kind === "party"
            ? await getPartyInventory(campaignId, uid)
            : await getCharacterInventory(campaignId, uid, next.characterId);
        if (id === requestId.current) setEntries(result);
      } catch (err) {
        console.error("Failed to load inventory:", err);
        if (id === requestId.current) {
          setEntriesError(getErrorMessage(err, "Failed to load inventory."));
        }
      } finally {
        if (id === requestId.current) setEntriesLoading(false);
      }
    },
    [campaignId],
  );

  useEffect(() => {
    if (Number.isNaN(campaignId)) {
      setLoadError("Invalid campaign.");
      setLoading(false);
      return;
    }

    let cancelled = false;

    async function init() {
      setLoading(true);
      setLoadError(null);
      const auth = await loadAuthData();
      if (cancelled) return;
      if (!auth) {
        setLoadError("Not logged in.");
        setLoading(false);
        return;
      }
      setUserId(auth.id);
      try {
        const result = await getInventoryCharacters(campaignId, auth.id);
        if (cancelled) return;
        setCharacters(result);
        if (autoSelectFirst) {
          const first: InventorySelection =
            result.length > 0
              ? { kind: "character", characterId: result[0].characterId }
              : { kind: "party" };
          setSelection(first);
          loadEntries(auth.id, first);
        }
      } catch (err) {
        if (cancelled) return;
        console.error("Failed to load characters:", err);
        setLoadError(getErrorMessage(err, "Failed to load characters."));
      } finally {
        if (!cancelled) setLoading(false);
      }
    }

    init();

    return () => {
      cancelled = true;
    };
  }, [campaignId, autoSelectFirst, loadEntries]);

  const select = useCallback(
    (next: InventorySelection) => {
      if (userId === null) return;
      setSelection(next);
      loadEntries(userId, next);
    },
    [userId, loadEntries],
  );

  // Every inventory mutation answers with the character's whole inventory.
  async function mutateCharacter(
    fallback: string,
    surface: boolean,
    request: (uid: number, characterId: number) => Promise<InventoryItemDTO[]>,
  ): Promise<void> {
    if (userId === null || selection?.kind !== "character") return;
    const id = requestId.current;
    if (surface) setMutationError(null);
    try {
      const result = await request(userId, selection.characterId);
      if (id === requestId.current) setEntries(result);
    } catch (err) {
      const message = getErrorMessage(err, fallback);
      if (surface && id === requestId.current) setMutationError(message);
      throw new Error(message);
    }
  }

  const loadCatalog = useCallback(async () => {
    if (userId === null) return;
    try {
      setCatalog(await getCatalog(campaignId, userId));
    } catch (err) {
      const message = getErrorMessage(err, "Failed to load item catalog.");
      setMutationError(message);
      throw new Error(message);
    }
  }, [campaignId, userId]);

  const selectedCharacter =
    selection?.kind === "character"
      ? characters.find((c) => c.characterId === selection.characterId) ?? null
      : null;

  return {
    userId,
    characters,
    loading,
    loadError,
    selection,
    selectedCharacter,
    isOwnerOfSelected: selectedCharacter !== null && selectedCharacter.ownerId === userId,
    select,
    entries,
    entriesLoading,
    entriesError,
    mutationError,
    attunedCount: countAttuned(entries),
    catalog,
    loadCatalog,
    addItem: (catalogItemId: number, quantity: number) =>
      mutateCharacter("Failed to add item.", false, (uid, characterId) =>
        addInventoryItem(campaignId, uid, characterId, { catalogItemId, quantity }),
      ),
    removeEntry: (entryId: number, quantity: number) =>
      mutateCharacter("Failed to remove item.", true, (uid, characterId) =>
        removeInventoryEntry(campaignId, uid, characterId, entryId, quantity),
      ),
    moveToParty: (entryId: number, quantity: number) =>
      mutateCharacter("Failed to move item to the party.", true, (uid, characterId) =>
        moveEntryToParty(campaignId, uid, characterId, entryId, quantity),
      ),
    setAttunement: (entryId: number, attuned: boolean) =>
      mutateCharacter("Failed to change attunement.", true, (uid, characterId) =>
        setEntryAttunement(campaignId, uid, characterId, entryId, attuned),
      ),
  };
}
