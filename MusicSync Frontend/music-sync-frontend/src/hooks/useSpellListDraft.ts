import { useState } from "react";
import { IdNameDTO, SpellListDTO } from "@/types/SpellsTypes";
import { SpellListClassesUpdate } from "@/hooks/useSpellLists";

export const DISCARD_CHANGES_MESSAGE = "Discard unsaved changes?";

export interface SpellListDraftChanges {
  classes: SpellListClassesUpdate | null;
  spellIds: number[] | null;
}

export interface UseSpellListDraftResult {
  homebrewClassIds: ReadonlySet<number>;
  spells: IdNameDTO[];
  toggleClass: (classId: number) => void;
  addSpell: (spell: IdNameDTO) => void;
  removeSpell: (spellId: number) => void;
  discard: () => void;
  isDirty: boolean;
  classesDirty: boolean;
  spellsDirty: boolean;
  saving: boolean;
  saveError: string | null;
  save: (saveFn: (changes: SpellListDraftChanges) => Promise<void>) => Promise<void>;
}

const NO_ITEMS: IdNameDTO[] = [];

function sortedIds(ids: Iterable<number>): number[] {
  return [...ids].sort((a, b) => a - b);
}

function sameIds(a: Iterable<number>, b: Iterable<number>): boolean {
  return sortedIds(new Set(a)).join(",") === sortedIds(new Set(b)).join(",");
}

export function useSpellListDraft(list: SpellListDTO | null): UseSpellListDraftResult {
  const listId = list?.id ?? null;
  const savedClasses = list?.homebrewClasses ?? NO_ITEMS;
  const savedSpells = list?.spells ?? NO_ITEMS;
  const savedClassIds = savedClasses.map((c) => c.id);
  const savedSpellIds = savedSpells.map((s) => s.id);
  const classesKey = `${listId}:${sortedIds(savedClassIds).join(",")}`;
  const spellsKey = `${listId}:${sortedIds(savedSpellIds).join(",")}`;

  const [classIds, setClassIds] = useState<Set<number>>(() => new Set(savedClassIds));
  const [classesBase, setClassesBase] = useState(classesKey);
  const [spells, setSpells] = useState<IdNameDTO[]>(savedSpells);
  const [spellsBase, setSpellsBase] = useState(spellsKey);
  const [draftListId, setDraftListId] = useState(listId);
  const [saving, setSaving] = useState(false);
  const [saveError, setSaveError] = useState<string | null>(null);

  // Re-sync a part of the draft whenever that part of the saved list
  // changes (another list selected, or a save landed). The parts are
  // tracked separately so a save where only the classes PUT went through
  // doesn't throw away the unsaved spell edits.
  if (classesBase !== classesKey) {
    setClassesBase(classesKey);
    setClassIds(new Set(savedClassIds));
  }
  if (spellsBase !== spellsKey) {
    setSpellsBase(spellsKey);
    setSpells(savedSpells);
  }
  if (draftListId !== listId) {
    setDraftListId(listId);
    setSaveError(null);
  }

  const classesDirty = list !== null && !sameIds(classIds, savedClassIds);
  const spellsDirty = list !== null && !sameIds(spells.map((s) => s.id), savedSpellIds);
  const isDirty = classesDirty || spellsDirty;

  function toggleClass(classId: number) {
    setClassIds((prev) => {
      const next = new Set(prev);
      if (next.has(classId)) next.delete(classId);
      else next.add(classId);
      return next;
    });
  }

  function addSpell(spell: IdNameDTO) {
    setSpells((prev) => (prev.some((s) => s.id === spell.id) ? prev : [...prev, spell]));
  }

  function removeSpell(spellId: number) {
    setSpells((prev) => prev.filter((s) => s.id !== spellId));
  }

  function discard() {
    setClassIds(new Set(savedClassIds));
    setSpells(savedSpells);
    setSaveError(null);
  }

  async function save(saveFn: (changes: SpellListDraftChanges) => Promise<void>) {
    if (!list || !isDirty) return;
    setSaving(true);
    setSaveError(null);
    try {
      await saveFn({
        classes: classesDirty
          ? {
              // The UI can't show global classes, so send the saved ones
              // back unchanged -- the PUT replaces both sets.
              globalClassIds: list.globalClasses.map((c) => c.id),
              homebrewClassIds: sortedIds(classIds),
            }
          : null,
        spellIds: spellsDirty ? spells.map((s) => s.id) : null,
      });
    } catch (err) {
      setSaveError((err as Error).message);
    } finally {
      setSaving(false);
    }
  }

  return {
    homebrewClassIds: classIds,
    spells,
    toggleClass,
    addSpell,
    removeSpell,
    discard,
    isDirty,
    classesDirty,
    spellsDirty,
    saving,
    saveError,
    save,
  };
}
