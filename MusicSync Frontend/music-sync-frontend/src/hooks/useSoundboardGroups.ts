import { useEffect, useMemo, useState, useCallback } from "react";
import { SoundboardGroupDTO, SoundboardSlot } from "@/types/MusicTypes";
import {
  getAllSoundboardGroups,
  createSoundboardGroup,
  editSoundboardGroup,
} from "@/services/musicService";

export function useSoundboardGroups(campaignId: number) {
  const [groups, setGroups] = useState<SoundboardGroupDTO[]>([]);
  const [activeGroupId, setActiveGroupId] = useState<number | null>(null);

  const fetchGroups = useCallback(async () => {
    const loaded = await getAllSoundboardGroups(campaignId);
    setGroups(loaded);
    if (loaded.length > 0 && activeGroupId === null) {
      setActiveGroupId(loaded[0].id);
    }
    return loaded;
  }, [campaignId, activeGroupId]);

  useEffect(() => {
    fetchGroups();
  }, [fetchGroups]);

  const activeGroup = useMemo(
    () => groups.find((g) => g.id === activeGroupId) ?? null,
    [groups, activeGroupId],
  );

  const createGroup = useCallback(async () => {
    const EMPTY_SLOTS: SoundboardSlot[] = Array.from(
      { length: 12 },
      (_, i) => ({ relativeId: i, label: null, sound: null, color: null }),
    );

    const newGroup = await createSoundboardGroup("New Board", EMPTY_SLOTS, campaignId);
    await fetchGroups();
    setActiveGroupId(newGroup.id);
    return newGroup;
  }, [campaignId, fetchGroups]);

  const saveGroup = useCallback(
    async (newName?: string) => {
      if (!activeGroup) return;

      const dense: SoundboardSlot[] = Array.from({ length: 12 }, (_, i) => {
        const existing = activeGroup.slots.find((s) => s.relativeId === i);
        return existing ?? { relativeId: i, label: null, sound: null, color: null };
      });

      const updated = await editSoundboardGroup(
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
