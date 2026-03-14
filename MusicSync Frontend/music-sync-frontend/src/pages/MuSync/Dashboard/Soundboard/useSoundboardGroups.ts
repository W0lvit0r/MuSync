import { useEffect, useMemo, useState, useCallback } from "react";
import {
  SoundboardGroupDTO,
  SoundboardSlot,
} from "@/pages/MuSync/Dashboard/MusicTypes";
import {
  getAllSoundboardGroups,
  createSoundboardGroup,
  editSoundboardGroup,
} from "@/pages/MuSync/Dashboard/Service/musicService";

export function useSoundboardGroups(campaignId: number) {
  const [groups, setGroups] = useState<SoundboardGroupDTO[]>([]);
  const [activeGroupId, setActiveGroupId] = useState<number | null>(null);

  // Load groups
  const fetchGroups = useCallback(async () => {
    const loaded = await getAllSoundboardGroups(campaignId);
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
    const EMPTY_SLOTS: SoundboardSlot[] = Array.from(
      { length: 12 },
      (_, i) => ({
        relativeId: i,
        label: null,
        sound: null,
        color: null,
      }),
    );

    const newGroup = await createSoundboardGroup(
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

      console.log("ACTIVEGROUP", activeGroup);

      // Normalize to a dense array
      const dense: SoundboardSlot[] = Array.from({ length: 12 }, (_, i) => {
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

      console.log("DENSE", dense);

      const updated = await editSoundboardGroup(
        newName || activeGroup.name,
        dense,
        activeGroup.id,
      );

      console.log("UPDATED", dense);

      await fetchGroups();
      setActiveGroupId(updated.id);

      return updated;
    },
    [activeGroup, fetchGroups],
  );

  // Update a single slot in-memory
  const updateSlot = useCallback(
    (index: number, slot: SoundboardSlot) => {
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
