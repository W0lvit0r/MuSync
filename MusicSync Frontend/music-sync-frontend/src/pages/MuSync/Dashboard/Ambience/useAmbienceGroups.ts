import { useEffect, useMemo, useState, useCallback } from "react";
import {
  AmbienceGroupDTO,
  AmbienceSlot,
} from "@/pages/MuSync/Dashboard/MusicTypes";
import {
  getAllAmbienceGroups,
  createAmbienceGroup,
  editAmbienceGroup,
} from "@/pages/MuSync/Dashboard/Service/musicService";

export function useAmbienceGroups(campaignId: number) {
  const [groups, setGroups] = useState<AmbienceGroupDTO[]>([]);
  const [activeGroupId, setActiveGroupId] = useState<number | null>(null);

  // Load groups
  const fetchGroups = useCallback(async () => {
    const loaded = await getAllAmbienceGroups(campaignId);
    setGroups(loaded);

    // If no active group is set yet, pick the first
    if (loaded.length > 0 && activeGroupId === null) {
      setActiveGroupId(loaded[0].id);
    }
    return loaded;
  }, [campaignId, activeGroupId]);

  useEffect(() => {
    fetchGroups();
  }, [fetchGroups]);

  // The currently selected group
  const activeGroup = useMemo(
    () => groups.find((g) => g.id === activeGroupId) ?? null,
    [groups, activeGroupId],
  );

  // Create a new board
  const createGroup = useCallback(async () => {
    const EMPTY_SLOTS: AmbienceSlot[] = Array.from({ length: 12 }, (_, i) => ({
      relativeId: i,
      label: null,
      sound: null,
      color: null,
    }));

    const newGroup = await createAmbienceGroup(
      "New Board",
      EMPTY_SLOTS,
      campaignId,
    );
    await fetchGroups();
    setActiveGroupId(newGroup.id);

    return newGroup;
  }, [campaignId, fetchGroups]);

  // Save group (slots)
  const saveGroup = useCallback(
    async (newName?: string) => {
      if (!activeGroup) return;

      // Normalize to a dense array
      const dense: AmbienceSlot[] = Array.from({ length: 12 }, (_, i) => {
        const existing = activeGroup.slots.find((s) => s.relativeId === i);
        return (
          existing ?? {
            relativeId: i,
            label: null,
            sound: null,
            color: null,
          }
        );
      });

      const updated = await editAmbienceGroup(
        newName || activeGroup.name,
        dense,
        activeGroup.id,
      );

      await fetchGroups();
      setActiveGroupId(updated.id);

      return updated;
    },
    [activeGroup, fetchGroups],
  );

  // Update a single slot in-memory
  const updateSlot = useCallback(
    (index: number, slot: AmbienceSlot) => {
      setGroups((prev) =>
        prev.map((g) => {
          if (g.id !== activeGroupId) return g;

          const dense = Array.from({ length: 12 }, (_, i) => {
            return (
              g.slots.find((s) => s.relativeId === i) ?? {
                relativeId: i,
                label: null,
                sound: null,
                color: null,
              }
            );
          });

          dense[index] = slot;

          return { ...g, slots: dense };
        }),
      );
    },
    [activeGroupId],
  );

  return {
    groups,
    activeGroup,
    activeGroupId,
    setActiveGroupId,

    fetchGroups,
    createGroup,
    saveGroup,
    updateSlot,
  };
}
