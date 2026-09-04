import { useCallback, useEffect, useState } from "react";
import {
  addInventoryItem,
  getCatalog,
  getInventory,
  moveToParty,
} from "@/services/inventoryService";
import {
  AddInventoryItemRequestDTO,
  CatalogItemDTO,
  InventoryItemDTO,
  PARTY_USER_ID,
} from "@/types/InventoryTypes";
import { loadAuthData } from "@/utils/storage";

export function useInventoryPlayerData(campaignId: number) {
  const [userId, setUserId] = useState<number | null>(null);
  const [viewingParty, setViewingParty] = useState(false);
  const [items, setItems] = useState<InventoryItemDTO[]>([]);
  const [catalog, setCatalog] = useState<CatalogItemDTO[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const fetchItems = useCallback(
    async (asParty: boolean, requesterId: number) => {
      setLoading(true);
      setError(null);
      try {
        const target = asParty ? PARTY_USER_ID : requesterId;
        const result = await getInventory(campaignId, target, requesterId);
        setItems(result);
      } catch (err) {
        console.error("Failed to load inventory:", err);
        setError("Failed to load inventory.");
      } finally {
        setLoading(false);
      }
    },
    [campaignId],
  );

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
      await fetchItems(false, auth.id);
    }

    init();

    return () => {
      cancelled = true;
    };
  }, [campaignId, fetchItems]);

  function toggleParty() {
    if (userId === null) return;
    const next = !viewingParty;
    setViewingParty(next);
    fetchItems(next, userId);
  }

  const loadCatalog = useCallback(async () => {
    if (userId === null) return;
    try {
      const result = await getCatalog(campaignId, userId);
      setCatalog(result);
    } catch (err) {
      console.error("Failed to load catalog:", err);
      setError("Failed to load item catalog.");
    }
  }, [campaignId, userId]);

  const addItem = useCallback(
    async (catalogItemId: number, quantity: number) => {
      if (userId === null) return;
      const dto: AddInventoryItemRequestDTO = { catalogItemId, quantity };
      const updated = await addInventoryItem(campaignId, userId, userId, dto);
      setItems((prev) => {
        const existing = prev.find((i) => i.id === updated.id);
        return existing
          ? prev.map((i) => (i.id === updated.id ? updated : i))
          : [...prev, updated];
      });
    },
    [campaignId, userId],
  );

  const moveItemToParty = useCallback(
    async (catalogItemId: number, quantity: number) => {
      if (userId === null) return;
      const updated = await moveToParty(
        campaignId,
        userId,
        catalogItemId,
        userId,
        { quantity },
      );
      setItems((prev) => {
        const held = prev.find((i) => i.catalogItem.id === catalogItemId);
        if (!held) return prev;
        const leftover = held.quantity - quantity;
        return leftover > 0
          ? prev.map((i) =>
              i.catalogItem.id === catalogItemId
                ? { ...i, quantity: leftover }
                : i,
            )
          : prev.filter((i) => i.catalogItem.id !== catalogItemId);
      });
      return updated;
    },
    [campaignId, userId],
  );

  return {
    userId,
    viewingParty,
    items,
    catalog,
    loading,
    error,
    toggleParty,
    loadCatalog,
    addItem,
    moveItemToParty,
  };
}
