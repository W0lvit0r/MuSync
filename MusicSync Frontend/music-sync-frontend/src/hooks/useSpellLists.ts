import { useCallback, useEffect, useState } from "react";
import {
  createSpellList,
  deleteSpellList,
  getSpellLists,
  renameSpellList,
  setSpellListClasses,
  setSpellListSpells,
} from "@/services/spellsService";
import { getClasses, getErrorMessage } from "@/services/classesService";
import { isGlobalClass } from "@/types/ClassesTypes";
import { SpellListDTO } from "@/types/SpellsTypes";
import { loadAuthData } from "@/utils/storage";

export interface SpellListClassesUpdate {
  classIds: number[];
}

export interface ClassOption {
  id: number;
  name: string;
  global: boolean;
}

export interface UseSpellListsResult {
  lists: SpellListDTO[];
  classOptions: ClassOption[];
  loading: boolean;
  error: string | null;
  selectedListId: number | null;
  selectedList: SpellListDTO | null;
  selectList: (listId: number | null) => void;
  createList: (name: string) => Promise<void>;
  renameList: (listId: number, name: string) => Promise<void>;
  deleteList: (listId: number) => Promise<void>;
  saveListContents: (
    listId: number,
    classes: SpellListClassesUpdate | null,
    spellIds: number[] | null,
  ) => Promise<void>;
}

export function useSpellLists(campaignId: number): UseSpellListsResult {
  const [userId, setUserId] = useState<number | null>(null);
  const [lists, setLists] = useState<SpellListDTO[]>([]);
  const [classOptions, setClassOptions] = useState<ClassOption[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [selectedListId, setSelectedListId] = useState<number | null>(null);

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
      setUserId(auth.id);
      try {
        const [loadedLists, classes] = await Promise.all([
          getSpellLists(campaignId, auth.id),
          getClasses(campaignId, auth.id),
        ]);
        if (cancelled) return;
        setLists(loadedLists);
        setClassOptions(classes.map((c) => ({ id: c.id, name: c.name, global: isGlobalClass(c) })));
      } catch (err) {
        if (cancelled) return;
        console.error("Failed to load spell lists:", err);
        setError(getErrorMessage(err, "Failed to load spell lists."));
      } finally {
        if (!cancelled) setLoading(false);
      }
    }

    load();

    return () => {
      cancelled = true;
    };
  }, [campaignId]);

  const reloadLists = useCallback(
    async (uid: number) => {
      try {
        setLists(await getSpellLists(campaignId, uid));
      } catch (err) {
        console.error("Failed to reload spell lists:", err);
      }
    },
    [campaignId],
  );

  const selectList = useCallback((listId: number | null) => {
    setSelectedListId(listId);
  }, []);

  const createList = useCallback(
    async (name: string) => {
      if (userId === null) return;
      let created: SpellListDTO;
      try {
        created = await createSpellList(campaignId, userId, name);
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to create spell list."));
      }
      await reloadLists(userId);
      setSelectedListId(created.id);
    },
    [campaignId, userId, reloadLists],
  );

  const renameList = useCallback(
    async (listId: number, name: string) => {
      if (userId === null) return;
      try {
        await renameSpellList(campaignId, userId, listId, name);
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to rename spell list."));
      }
      await reloadLists(userId);
    },
    [campaignId, userId, reloadLists],
  );

  const deleteList = useCallback(
    async (listId: number) => {
      if (userId === null) return;
      try {
        await deleteSpellList(campaignId, userId, listId);
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to delete spell list."));
      }
      setSelectedListId((prev) => (prev === listId ? null : prev));
      await reloadLists(userId);
    },
    [campaignId, userId, reloadLists],
  );

  const saveListContents = useCallback(
    async (
      listId: number,
      classes: SpellListClassesUpdate | null,
      spellIds: number[] | null,
    ) => {
      if (userId === null) return;
      try {
        if (classes) {
          await setSpellListClasses(campaignId, userId, listId, classes.classIds);
        }
        if (spellIds) {
          await setSpellListSpells(campaignId, userId, listId, spellIds);
        }
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to save spell list."));
      } finally {
        // Reload even on failure: the classes PUT may have gone through
        // before the spells PUT failed.
        await reloadLists(userId);
      }
    },
    [campaignId, userId, reloadLists],
  );

  const selectedList = lists.find((l) => l.id === selectedListId) ?? null;

  return {
    lists,
    classOptions,
    loading,
    error,
    selectedListId,
    selectedList,
    selectList,
    createList,
    renameList,
    deleteList,
    saveListContents,
  };
}
