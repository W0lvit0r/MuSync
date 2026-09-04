import { useCallback, useEffect, useState } from "react";
import { getInventory, moveToParty } from "@/services/inventoryService";
import { InventoryItemDTO, PARTY_USER_ID } from "@/types/InventoryTypes";
import { loadAuthData } from "@/utils/storage";

export function useInventoryPlayerData(campaignId: number) {
  const [userId, setUserId] = useState<number | null>(null);
  const [viewingParty, setViewingParty] = useState(false);
  const [items, setItems] = useState<InventoryItemDTO[]>([]);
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
    loading,
    error,
    toggleParty,
    moveItemToParty,
  };
}
