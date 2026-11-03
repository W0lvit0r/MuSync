import { useCallback, useEffect, useMemo, useState } from "react";
import {
  createCharacter,
  deleteImportAdjustment,
  getCatalogSpells,
  getCharacterCatalog,
  getCharacterForEdit,
  getDraftFieldErrors,
  getErrorMessage,
  getProficiencyLabels,
  updateCharacter,
} from "@/services/characterSheetService";
import type {
  BackgroundDraft,
  CatalogSpell,
  CharacterCatalog,
  CharacterDraft,
  CharacterDraftRequest,
  CharacterEditorData,
  ClassEntryDraft,
  DraftFieldError,
  EditorFeat,
  FeatScoreIncrease,
  ImportAdjustmentRow,
  PickDraft,
  StoredProficiencies,
} from "@/types/CharacterEditorTypes";
import type { Ability, ProficiencyLabelsDTO } from "@/types/CharacterSheetTypes";
import {
  draftSpellBlocks, NO_SPELL_CONTEXT, type SpellBlock, type SpellContext,
} from "@/pages/CharacterEditor/classSpells";
import { trimDraft, type FeatContext } from "@/pages/CharacterEditor/feats";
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
    // B3b: the entry's stored chosen spells travel with the draft.
    classes: (data.classes ?? []).map((c) => ({
      classId: c.classId,
      level: c.level,
      subclassId: c.subclassId ?? null,
      ...(c.spellIds != null ? { spellIds: c.spellIds } : {}),
    })),
    speciesId: data.speciesId ?? null,
    size: data.size ?? null,
    picks: (data.picks ?? []).map(pickFromEditor),
    // B2b: the row's name and unmet prerequisites stay in the feat context.
    feats: (data.feats ?? []).map((f) => ({
      id: f.id,
      featId: f.featId ?? null,
      choiceFeatureId: f.choiceFeatureId ?? null,
      picks: (f.picks ?? []).map(pickFromEditor),
    })),
    // C2: a PDF-only background (no link) is no background in the draft.
    background: data.background?.backgroundId == null ? null : {
      backgroundId: data.background.backgroundId,
      replacements: (data.background.replacements ?? []).map((row) => ({
        replacedSkillId: row.replacedSkillId ?? null,
        replacedTool: row.replacedTool ?? null,
        replacementSkillId: row.replacementSkillId ?? null,
        replacementTool: row.replacementTool ?? null,
      })),
      equipmentItemIds: data.background.equipmentItemIds ?? [],
    },
  };
}

// C2 P1: a save always sends the background object; backgroundId null means
// none (an absent key would leave the stored link alone).
const NO_BACKGROUND: BackgroundDraft = { backgroundId: null, replacements: [], equipmentItemIds: [] };

function pickFromEditor(p: PickDraft): PickDraft {
  return {
    featureId: p.featureId,
    optionIds: p.optionIds ?? [],
    values: p.values ?? [],
    skillIds: p.skillIds ?? [],
    abilities: p.abilities ?? [],
    // B3a: the server replaces the stored picks with the sent ones (the save
    // sends spellPicks: true), so the stored spell picks travel with the draft.
    spellIds: p.spellIds ?? [],
  };
}

// B3b: what the spell rules read from the stored character, keyed by class
// id (P7). Two stored entries of one class (only an import can make one)
// share one baseline, as on the server.
function spellContextFromEditor(data: CharacterEditorData): SpellContext {
  const context: SpellContext = {
    baseline: {},
    abilities: data.spellcastingAbilities ?? {},
    subclassIds: {},
    chosenElsewhere: data.spellsChosenElsewhere ?? {},
  };
  for (const entry of data.classes ?? []) {
    const stored = context.baseline[entry.classId] ?? [];
    context.baseline[entry.classId] = [...stored, ...(entry.spellIds ?? []).filter((id) => !stored.includes(id))];
    if (!(entry.classId in context.subclassIds)) context.subclassIds[entry.classId] = entry.subclassId ?? null;
  }
  return context;
}

// B3b: the classes of a save. An entry with a spell block sends its chosen
// spells; any other entry sends no `spellIds` key, so the server leaves its
// spells alone (T13).
function classesForSave(draft: CharacterDraft, blocks: SpellBlock[]): ClassEntryDraft[] {
  return draft.classes.map((entry, index) => {
    if (entry == null) return entry;
    const sent: ClassEntryDraft = { ...entry };
    delete sent.spellIds;
    const block = blocks.find((b) => b.index === index);
    return block ? { ...sent, spellIds: block.chosen } : sent;
  });
}

const NO_PROFICIENCIES: StoredProficiencies = { armor: [], weapons: [], tools: [] };
const NO_BONUSES: Partial<Record<Ability, number>> = {};

// The labels only sharpen the client-side pick check; without them the
// server stays the judge of an unknown constant.
async function loadProficiencyLabels(): Promise<ProficiencyLabelsDTO | null> {
  try {
    return (await getProficiencyLabels()) ?? null;
  } catch (err) {
    console.error("Failed to load the proficiency labels:", err);
    return null;
  }
}

// B3a: the member spell list only sharpens the client-side spell rules and
// feeds the spell picker; without it the server stays the judge of a spell
// pick, and the stored spell picks are kept as they are.
async function loadCatalogSpells(campaignId: number, userId: number): Promise<CatalogSpell[] | null> {
  try {
    return (await getCatalogSpells(campaignId, userId)) ?? null;
  } catch (err) {
    console.error("Failed to load the spell list:", err);
    return null;
  }
}

// Holds the whole character as a browser-side draft (C1); `save` validates
// it with the server's rules and writes it in one request.
export function useCharacterDraft(campaignId: number, characterId: number | null) {
  const [userId, setUserId] = useState<number | null>(null);
  const [catalog, setCatalog] = useState<CharacterCatalog | null>(null);
  // B3a: the member spell list; null when it could not be loaded (loading is `loading`).
  const [spells, setSpells] = useState<CatalogSpell[] | null>(null);
  const [draft, setDraftState] = useState<CharacterDraft>(emptyDraft);
  const [dirty, setDirty] = useState(false);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [adjustments, setAdjustments] = useState<ImportAdjustmentRow[]>([]);
  const [unlinkedClassNames, setUnlinkedClassNames] = useState<string[]>([]);
  // The stored base scores in edit mode (null when creating): an imported
  // score above 20 stays valid while unchanged.
  const [originalAbilities, setOriginalAbilities] = useState<CharacterDraft["abilities"] | null>(null);
  // B1 P3: the skills the stored character is proficient in ([] when creating).
  const [proficientSkillIds, setProficientSkillIds] = useState<number[]>([]);
  // B2a D10: an imported character's stored scores are the PDF's final ones
  // (false when creating).
  const [imported, setImported] = useState(false);
  // B2a P7: the "+1" picks of the stored character's feats ([] when creating).
  const [featScoreIncreases, setFeatScoreIncreases] = useState<FeatScoreIncrease[]>([]);
  const [proficiencyLabels, setProficiencyLabels] = useState<ProficiencyLabelsDTO | null>(null);
  // B2b: the stored feat rows, proficiency sets and spellcasting (empty when creating).
  const [storedFeats, setStoredFeats] = useState<EditorFeat[]>([]);
  const [storedProficiencies, setStoredProficiencies] = useState<StoredProficiencies>(NO_PROFICIENCIES);
  const [importedSpellcasting, setImportedSpellcasting] = useState(false);
  const [unlinkedClassLevels, setUnlinkedClassLevels] = useState(0);
  const [manualScoreBonuses, setManualScoreBonuses] = useState<Partial<Record<Ability, number>>>(NO_BONUSES);
  // B3b: the stored chosen spells per class and what else the spell rules
  // read from the stored character (empty when creating).
  const [spellContext, setSpellContext] = useState<SpellContext>(NO_SPELL_CONTEXT);
  // B6: what trimPicks and trimFeats dropped from the stored draft when the editor loaded.
  const [loadNotices, setLoadNotices] = useState<string[]>([]);
  // C2: the stored character's linked background (null when creating or without
  // a link); items and gold are granted only when the saved background differs
  // (gold only for a background not in backgroundsWithGold).
  const [originalBackgroundId, setOriginalBackgroundId] = useState<number | null>(null);
  // C2: the stored background text, shown while nothing is linked.
  const [backgroundText, setBackgroundText] = useState<string | null>(null);
  // The backgrounds the stored character has received gold from (none when creating).
  const [backgroundsWithGold, setBackgroundsWithGold] = useState<number[]>([]);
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
        const [loadedCatalog, editorData, labels, loadedSpells] = await Promise.all([
          getCharacterCatalog(campaignId, auth.id),
          characterId === null ? Promise.resolve(null) : getCharacterForEdit(campaignId, characterId, auth.id),
          loadProficiencyLabels(),
          loadCatalogSpells(campaignId, auth.id),
        ]);
        if (cancelled) return;
        setCatalog(loadedCatalog);
        setProficiencyLabels(labels);
        setSpells(loadedSpells);
        if (editorData) {
          const loaded = draftFromEditor(editorData);
          const context: FeatContext = {
            imported: editorData.imported ?? false,
            storedFeats: editorData.feats ?? [],
            storedProficiencies: editorData.storedProficiencies ?? NO_PROFICIENCIES,
            importedSpellcasting: editorData.importedSpellcasting ?? false,
            adjustments: editorData.adjustments ?? [],
            unlinkedClassLevels: editorData.unlinkedClassLevels ?? 0,
            manualScoreBonuses: editorData.manualScoreBonuses ?? NO_BONUSES,
          };
          // B6/P12, F12: stored picks and feats the catalogue no longer
          // allows are dropped once, here; the draft stays clean. B3a S15:
          // so are stored spell picks that no longer fit their choice, when
          // the spell list is loaded. B3b: the classes' chosen spells are
          // all stored ones here, so none of them is trimmed.
          const loadedSpellContext = spellContextFromEditor(editorData);
          const trimmed = trimDraft(loaded, loadedCatalog, context, loadedSpells, loadedSpellContext, labels);
          setSpellContext(loadedSpellContext);
          setOriginalBackgroundId(loaded.background?.backgroundId ?? null);
          setBackgroundText(editorData.backgroundText ?? null);
          setBackgroundsWithGold(editorData.backgroundsWithGold ?? []);
          setDraftState(trimmed.draft);
          setLoadNotices(trimmed.notices);
          setOriginalAbilities(loaded.abilities);
          setProficientSkillIds(editorData.proficientSkillIds ?? []);
          setImported(context.imported);
          setStoredFeats(context.storedFeats);
          setStoredProficiencies(context.storedProficiencies);
          setImportedSpellcasting(context.importedSpellcasting);
          setUnlinkedClassLevels(context.unlinkedClassLevels);
          setManualScoreBonuses(context.manualScoreBonuses);
          setFeatScoreIncreases(editorData.featScoreIncreases ?? []);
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

  // B2b: what the feat rules read from the stored character.
  const featContext = useMemo<FeatContext>(() => ({
    imported,
    storedFeats,
    storedProficiencies,
    importedSpellcasting,
    adjustments,
    unlinkedClassLevels,
    manualScoreBonuses,
  }), [imported, storedFeats, storedProficiencies, importedSpellcasting, adjustments, unlinkedClassLevels,
    manualScoreBonuses]);

  const save = useCallback(async (): Promise<SaveResult> => {
    if (catalog === null || userId === null) {
      return { ok: false, errors: [], message: LOAD_ERROR };
    }
    const errors = validateDraft(draft, catalog, originalAbilities, proficientSkillIds, proficiencyLabels, featContext,
      spells, spellContext, originalBackgroundId);
    if (errors.length > 0) return { ok: false, errors, message: null };

    setSaving(true);
    try {
      // B3a: the one place every save passes through. The flag tells the
      // server the sent picks replace the stored spell picks too. B3b: only
      // the entries with a spell block send their chosen spells.
      const blocks = draftSpellBlocks(draft, catalog, spellContext, featContext);
      const body: CharacterDraftRequest = {
        ...draft,
        classes: classesForSave(draft, blocks),
        background: draft.background ?? NO_BACKGROUND,
        spellPicks: true,
      };
      const saved = characterId === null
        ? await createCharacter(campaignId, userId, body)
        : await updateCharacter(campaignId, characterId, userId, body);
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
  }, [campaignId, characterId, catalog, draft, originalAbilities, proficientSkillIds, proficiencyLabels, featContext,
    spells, spellContext, originalBackgroundId, userId]);

  // Deletes one "Imported adjustment" row on the server right away; it is
  // not part of the draft. Rejects on failure so the caller can report it.
  const removeAdjustment = useCallback(async (row: ImportAdjustmentRow): Promise<void> => {
    if (characterId === null || userId === null) return;
    const updated = await deleteImportAdjustment(campaignId, characterId, userId, row.kind, row.id);
    setAdjustments(updated.adjustments ?? []);
  }, [campaignId, characterId, userId]);

  return {
    userId,
    catalog,
    spells,
    draft,
    setDraft,
    dirty,
    loading,
    loadError,
    adjustments,
    unlinkedClassNames,
    originalAbilities,
    proficientSkillIds,
    imported,
    featScoreIncreases,
    featContext,
    spellContext,
    proficiencyLabels,
    loadNotices,
    originalBackgroundId,
    backgroundText,
    backgroundsWithGold,
    removeAdjustment,
    saving,
    save,
  };
}
