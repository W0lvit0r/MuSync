import { useCallback, useEffect, useState } from "react";
import { getCampaignById } from "@/services/campaignService";
import { getUserById } from "@/services/userService";
import {
  addInventoryItem,
  createCatalogItem,
  getCatalog,
  getInventory,
  removeInventoryItem,
} from "@/services/inventoryService";
import {
  CatalogItemDTO,
  CreateCatalogItemRequestDTO,
  InventoryItemDTO,
  PARTY_USER_ID,
} from "@/types/InventoryTypes";
import { loadAuthData } from "@/utils/storage";

export interface InventoryPlayerOption {
  userId: number;
  label: string;
}

const PARTY_OPTION: InventoryPlayerOption = {
  userId: PARTY_USER_ID,
  label: "Party Inventory",
};

export function useInventoryDMData(campaignId: number) {
  const [dmUserId, setDmUserId] = useState<number | null>(null);
  const [players, setPlayers] = useState<InventoryPlayerOption[]>([]);
  const [selectedUserId, setSelectedUserId] = useState<number | null>(null);
  const [items, setItems] = useState<InventoryItemDTO[]>([]);
  const [catalog, setCatalog] = useState<CatalogItemDTO[]>([]);
  const [loading, setLoading] = useState(true);
  const [itemsLoading, setItemsLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (Number.isNaN(campaignId)) {
      setError("Invalid campaign.");
      setLoading(false);
      return;
    }

    let cancelled = false;

    async function load() {
      setLoading(true);
      setError(null);

      const auth = await loadAuthData();
      if (cancelled) return;
      if (!auth) {
        setError("Not logged in.");
        setLoading(false);
        return;
      }
      setDmUserId(auth.id);

      try {
        const campaign = await getCampaignById(campaignId);
        if (cancelled) return;

        const playerIds = campaign.userIds.filter(
          (id) => id !== campaign.ownerId,
        );
        const resolved = await Promise.all(
          playerIds.map(async (id) => {
            const user = await getUserById(id);
            return { userId: id, label: user.name };
          }),
        );
        if (cancelled) return;

        setPlayers([...resolved, PARTY_OPTION]);
      } catch (err) {
        console.error("Failed to load campaign players:", err);
        if (!cancelled) setError("Failed to load campaign players.");
      } finally {
        if (!cancelled) setLoading(false);
      }
    }

    load();

    return () => {
      cancelled = true;
    };
  }, [campaignId]);

  const selectPlayer = useCallback(
    async (targetUserId: number) => {
      if (dmUserId === null) return;
      setSelectedUserId(targetUserId);
      setItemsLoading(true);
      setError(null);
      try {
        const result = await getInventory(campaignId, targetUserId, dmUserId);
        setItems(result);
      } catch (err) {
        console.error("Failed to load inventory:", err);
        setError("Failed to load inventory.");
      } finally {
        setItemsLoading(false);
      }
    },
    [campaignId, dmUserId],
  );

  const loadCatalog = useCallback(async () => {
    if (dmUserId === null) return;
    try {
      const result = await getCatalog(campaignId, dmUserId);
      setCatalog(result);
    } catch (err) {
      console.error("Failed to load catalog:", err);
      setError("Failed to load item catalog.");
    }
  }, [campaignId, dmUserId]);

  const addItem = useCallback(
    async (catalogItemId: number, quantity: number) => {
      if (dmUserId === null || selectedUserId === null) return;
      const updated = await addInventoryItem(
        campaignId,
        selectedUserId,
        dmUserId,
        { catalogItemId, quantity },
      );
      setItems((prev) => {
        const existing = prev.find((i) => i.id === updated.id);
        return existing
          ? prev.map((i) => (i.id === updated.id ? updated : i))
          : [...prev, updated];
      });
    },
    [campaignId, dmUserId, selectedUserId],
  );

  const removeItem = useCallback(
    async (
      catalogItemId: number,
      inventoryItemId: number,
      quantity: number,
    ) => {
      if (dmUserId === null || selectedUserId === null) return;
      const updated = await removeInventoryItem(
        campaignId,
        selectedUserId,
        dmUserId,
        { catalogItemId, quantity },
      );
      setItems((prev) =>
        updated
          ? prev.map((i) => (i.id === updated.id ? updated : i))
          : prev.filter((i) => i.id !== inventoryItemId),
      );
    },
    [campaignId, dmUserId, selectedUserId],
  );

  const createItem = useCallback(
    async (dto: CreateCatalogItemRequestDTO) => {
      if (dmUserId === null) return;
      const created = await createCatalogItem(campaignId, dmUserId, dto);
      setCatalog((prev) => [...prev, created]);
    },
    [campaignId, dmUserId],
  );

  return {
    dmUserId,
    players,
    selectedUserId,
    items,
    catalog,
    loading,
    itemsLoading,
    error,
    selectPlayer,
    loadCatalog,
    addItem,
    removeItem,
    createItem,
  };
}
