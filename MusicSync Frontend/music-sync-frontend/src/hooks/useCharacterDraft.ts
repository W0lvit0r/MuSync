import { useCallback, useEffect, useState } from "react";
import {
  createCharacter,
  deleteImportAdjustment,
  getCharacterCatalog,
  getCharacterForEdit,
  getDraftFieldErrors,
  getErrorMessage,
  updateCharacter,
} from "@/services/characterSheetService";
import type {
  CharacterCatalog,
  CharacterDraft,
  CharacterEditorData,
  DraftFieldError,
  ImportAdjustmentRow,
} from "@/types/CharacterEditorTypes";
import { ABILITIES, emptyDraft, validateDraft } from "@/pages/CharacterEditor/validateDraft";
import { loadAuthData } from "@/utils/storage";

export type DraftUpdate = Partial<CharacterDraft> | ((draft: CharacterDraft) => CharacterDraft);

export type SaveResult =
  | { ok: true; characterId: number }
  | { ok: false; errors: DraftFieldError[]; message: string | null };

const LOAD_ERROR = "Failed to load the character editor.";

// The editor data may carry nulls for unset text and lack ability keys;
// the draft always holds strings and all six abilities.
function draftFromEditor(data: CharacterEditorData): CharacterDraft {
  const abilities = Object.fromEntries(
    ABILITIES.map((a) => [a, data.abilities?.[a] ?? null]),
  ) as CharacterDraft["abilities"];
  return {
    name: data.name ?? "",
    age: data.age ?? "",
    faith: data.faith ?? "",
    hair: data.hair ?? "",
    skin: data.skin ?? "",
    eyes: data.eyes ?? "",
    height: data.height ?? "",
    weight: data.weight ?? "",
    gender: data.gender ?? "",
    alignment: data.alignment ?? null,
    abilities,
    classes: (data.classes ?? []).map((c) => ({ classId: c.classId, level: c.level, subclassId: c.subclassId ?? null })),
    speciesId: data.speciesId ?? null,
    size: data.size ?? null,
  };
}

// Holds the whole character as a browser-side draft (C1); `save` validates
// it with the server's rules and writes it in one request.
export function useCharacterDraft(campaignId: number, characterId: number | null) {
  const [userId, setUserId] = useState<number | null>(null);
  const [catalog, setCatalog] = useState<CharacterCatalog | null>(null);
  const [draft, setDraftState] = useState<CharacterDraft>(emptyDraft);
  const [dirty, setDirty] = useState(false);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [adjustments, setAdjustments] = useState<ImportAdjustmentRow[]>([]);
  const [unlinkedClassNames, setUnlinkedClassNames] = useState<string[]>([]);
  // The stored base scores in edit mode (null when creating): an imported
  // score above 20 stays valid while unchanged.
  const [originalAbilities, setOriginalAbilities] = useState<CharacterDraft["abilities"] | null>(null);
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    let cancelled = false;

    async function init() {
      if (Number.isNaN(campaignId) || (characterId !== null && Number.isNaN(characterId))) {
        setLoadError(LOAD_ERROR);
        setLoading(false);
        return;
      }
      const auth = await loadAuthData();
      if (cancelled) return;
      if (!auth) {
        setLoadError("Not logged in.");
        setLoading(false);
        return;
      }
      setUserId(auth.id);
      try {
        const [loadedCatalog, editorData] = await Promise.all([
          getCharacterCatalog(campaignId, auth.id),
          characterId === null ? Promise.resolve(null) : getCharacterForEdit(campaignId, characterId, auth.id),
        ]);
        if (cancelled) return;
        setCatalog(loadedCatalog);
        if (editorData) {
          const loaded = draftFromEditor(editorData);
          setDraftState(loaded);
          setOriginalAbilities(loaded.abilities);
          setAdjustments(editorData.adjustments ?? []);
          setUnlinkedClassNames(editorData.unlinkedClassNames ?? []);
        }
      } catch (err) {
        console.error("Failed to load the character editor:", err);
        if (!cancelled) setLoadError(getErrorMessage(err, LOAD_ERROR));
      } finally {
        if (!cancelled) setLoading(false);
      }
    }

    init();
    return () => {
      cancelled = true;
    };
  }, [campaignId, characterId]);

  const setDraft = useCallback((update: DraftUpdate) => {
    setDraftState((prev) => (typeof update === "function" ? update(prev) : { ...prev, ...update }));
    setDirty(true);
  }, []);

  const save = useCallback(async (): Promise<SaveResult> => {
    if (catalog === null || userId === null) {
      return { ok: false, errors: [], message: LOAD_ERROR };
    }
    const errors = validateDraft(draft, catalog, originalAbilities);
    if (errors.length > 0) return { ok: false, errors, message: null };

    setSaving(true);
    try {
      const saved = characterId === null
        ? await createCharacter(campaignId, userId, draft)
        : await updateCharacter(campaignId, characterId, userId, draft);
      setDirty(false);
      return { ok: true, characterId: saved.id };
    } catch (err) {
      console.error("Failed to save the character:", err);
      const fieldErrors = getDraftFieldErrors(err);
      if (fieldErrors) return { ok: false, errors: fieldErrors, message: null };
      return { ok: false, errors: [], message: getErrorMessage(err, "Failed to save the character.") };
    } finally {
      setSaving(false);
    }
  }, [campaignId, characterId, catalog, draft, originalAbilities, userId]);

  // Deletes one "Imported adjustment" row on the server right away; it is
  // not part of the draft. Rejects on failure so the caller can report it.
  const removeAdjustment = useCallback(async (row: ImportAdjustmentRow): Promise<void> => {
    if (characterId === null || userId === null) return;
    const updated = await deleteImportAdjustment(campaignId, characterId, userId, row.kind, row.id);
    setAdjustments(updated.adjustments ?? []);
  }, [campaignId, characterId, userId]);

  return {
    catalog,
    draft,
    setDraft,
    dirty,
    loading,
    loadError,
    adjustments,
    unlinkedClassNames,
    originalAbilities,
    removeAdjustment,
    saving,
    save,
  };
}
