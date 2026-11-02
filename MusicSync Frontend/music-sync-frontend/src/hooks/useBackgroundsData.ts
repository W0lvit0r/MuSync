import { useCallback, useEffect, useRef, useState } from "react";
import {
  createBackground as createBackgroundRequest,
  deleteBackground as deleteBackgroundRequest,
  getBackground,
  getBackgrounds,
  updateBackground as updateBackgroundRequest,
} from "@/services/backgroundsService";
import {
  FeatureTreeRoot,
  treeCreateAction,
  treeCreateEffect,
  treeCreateFeature,
  treeCreateOption,
  treeCreatePassive,
  treeDeleteAction,
  treeDeleteEffect,
  treeDeleteFeature,
  treeDeletePassive,
  treeUpdateAction,
  treeUpdateEffect,
  treeUpdateFeature,
  treeUpdatePassive,
} from "@/services/featureTreeService";
import { getErrorMessage } from "@/services/classesService";
import { getCatalog } from "@/services/inventoryService";
import { getProficiencyLabels, getSkillDefinitions } from "@/services/characterSheetService";
import { getSpells } from "@/services/spellsService";
import { ProficiencyLabelsDTO } from "@/types/CharacterSheetTypes";
import { FeatureRequestDTO, SkillDefinitionDTO, SpellSummaryDTO } from "@/types/ClassesTypes";
import {
  BackgroundDTO,
  BackgroundItemDTO,
  BackgroundRequestDTO,
  BackgroundSummaryDTO,
  toBackgroundSummary,
} from "@/types/BackgroundsTypes";
import type { FeatureTreeApi } from "@/pages/DmSpace/FeatureTree";
import { loadAuthData } from "@/utils/storage";

// A background's parts are flat: no nested Selections, so no createSelection.
export type BackgroundTreeApi = FeatureTreeApi & {
  createFeature: (dto: FeatureRequestDTO) => Promise<void>;
};

export interface UseBackgroundsDataResult {
  backgrounds: BackgroundSummaryDTO[];
  loading: boolean;
  error: string | null;
  selected: BackgroundDTO | null;
  selectedLoading: boolean;
  selectedError: string | null;
  selectBackground: (backgroundId: number | null) => Promise<void>;
  createBackground: (dto: BackgroundRequestDTO) => Promise<BackgroundDTO>;
  updateBackground: (backgroundId: number, dto: BackgroundRequestDTO) => Promise<void>;
  deleteBackground: (backgroundId: number) => Promise<void>;
  treeApiFor: (backgroundId: number) => BackgroundTreeApi;
  // The catalogue items an equipment row can offer. A failure is non-fatal.
  items: BackgroundItemDTO[];
  itemsError: string | null;
  proficiencyLabels: ProficiencyLabelsDTO | null;
  skillDefinitions: SkillDefinitionDTO[];
  spells: SpellSummaryDTO[];
  referenceError: string | null;
}

export function useBackgroundsData(campaignId: number): UseBackgroundsDataResult {
  const [dmUserId, setDmUserId] = useState<number | null>(null);
  const [backgrounds, setBackgrounds] = useState<BackgroundSummaryDTO[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [selected, setSelected] = useState<BackgroundDTO | null>(null);
  const [selectedLoading, setSelectedLoading] = useState(false);
  const [selectedError, setSelectedError] = useState<string | null>(null);
  const [items, setItems] = useState<BackgroundItemDTO[]>([]);
  const [itemsError, setItemsError] = useState<string | null>(null);
  const [proficiencyLabels, setProficiencyLabels] = useState<ProficiencyLabelsDTO | null>(null);
  const [skillDefinitions, setSkillDefinitions] = useState<SkillDefinitionDTO[]>([]);
  const [spells, setSpells] = useState<SpellSummaryDTO[]>([]);
  const [referenceError, setReferenceError] = useState<string | null>(null);
  // Only the latest selectBackground call may set the detail (fast clicking).
  const selectSeq = useRef(0);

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
      setDmUserId(auth.id);
      loadItems(auth.id);
      loadReferenceData(auth.id);
      try {
        const result = await getBackgrounds(campaignId, auth.id);
        if (!cancelled) setBackgrounds(result);
      } catch (err) {
        if (cancelled) return;
        console.error("Failed to load backgrounds:", err);
        setError(getErrorMessage(err, "Failed to load backgrounds."));
      } finally {
        if (!cancelled) setLoading(false);
      }
    }

    // The equipment editor's item list. Without it rows still show and save.
    async function loadItems(userId: number) {
      setItemsError(null);
      try {
        const catalog = await getCatalog(campaignId, userId);
        if (!cancelled) setItems(catalog.map((i) => ({ id: i.id, name: i.name })));
      } catch (err) {
        if (cancelled) return;
        console.error("Failed to load the item list:", err);
        setItemsError("Failed to load the item list.");
      }
    }

    // The Effect editor needs skills and spells, its proficiency labels the names.
    async function loadReferenceData(userId: number) {
      setReferenceError(null);
      try {
        const [skills, spellList, labels] = await Promise.all([
          getSkillDefinitions(),
          getSpells(campaignId, userId),
          getProficiencyLabels(),
        ]);
        if (cancelled) return;
        setSkillDefinitions(skills);
        setSpells(spellList);
        setProficiencyLabels(labels);
      } catch (err) {
        if (cancelled) return;
        console.error("Failed to load background reference data:", err);
        setReferenceError("Failed to load spells, skills and proficiencies.");
      }
    }

    load();
    return () => {
      cancelled = true;
    };
  }, [campaignId]);

  // A mutation's BackgroundDTO replaces the detail and refreshes its list entry.
  const replaceBackground = useCallback((updated: BackgroundDTO) => {
    setSelected((prev) => (prev !== null && prev.id === updated.id ? updated : prev));
    setBackgrounds((prev) => prev.map((b) => (b.id === updated.id ? toBackgroundSummary(updated) : b)));
  }, []);

  const selectBackground = useCallback(
    async (backgroundId: number | null) => {
      const seq = ++selectSeq.current;
      setSelectedError(null);
      if (backgroundId === null || dmUserId === null) {
        setSelected(null);
        setSelectedLoading(false);
        return;
      }
      setSelectedLoading(true);
      try {
        const background = await getBackground(campaignId, dmUserId, backgroundId);
        if (seq === selectSeq.current) setSelected(background);
      } catch (err) {
        if (seq !== selectSeq.current) return;
        setSelected(null);
        setSelectedError(getErrorMessage(err, "Failed to load background."));
      } finally {
        if (seq === selectSeq.current) setSelectedLoading(false);
      }
    },
    [campaignId, dmUserId],
  );

  const createBackgroundFn = useCallback(
    async (dto: BackgroundRequestDTO): Promise<BackgroundDTO> => {
      if (dmUserId === null) throw new Error("Failed to create background.");
      let created: BackgroundDTO;
      try {
        created = await createBackgroundRequest(campaignId, dmUserId, dto);
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to create background."));
      }
      selectSeq.current++;
      setBackgrounds((prev) => [...prev, toBackgroundSummary(created)]);
      setSelected(created);
      setSelectedError(null);
      setSelectedLoading(false);
      return created;
    },
    [campaignId, dmUserId],
  );

  const updateBackgroundFn = useCallback(
    async (backgroundId: number, dto: BackgroundRequestDTO) => {
      if (dmUserId === null) return;
      try {
        replaceBackground(await updateBackgroundRequest(campaignId, dmUserId, backgroundId, dto));
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to save background."));
      }
    },
    [campaignId, dmUserId, replaceBackground],
  );

  const deleteBackgroundFn = useCallback(
    async (backgroundId: number) => {
      if (dmUserId === null) return;
      try {
        await deleteBackgroundRequest(campaignId, dmUserId, backgroundId);
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to delete background."));
      }
      setBackgrounds((prev) => prev.filter((b) => b.id !== backgroundId));
      setSelected((prev) => (prev !== null && prev.id === backgroundId ? null : prev));
    },
    [campaignId, dmUserId],
  );

  const treeApiFor = useCallback(
    (backgroundId: number): BackgroundTreeApi => {
      const root: FeatureTreeRoot = { kind: "background", id: backgroundId };

      async function mutate(call: (dmId: number) => Promise<BackgroundDTO>, fallback: string): Promise<void> {
        if (dmUserId === null) return;
        try {
          replaceBackground(await call(dmUserId));
        } catch (err) {
          throw new Error(getErrorMessage(err, fallback));
        }
      }

      return {
        createFeature: (dto) =>
          mutate((dmId) => treeCreateFeature<BackgroundDTO>(campaignId, dmId, root, dto), "Failed to create feature."),
        updateFeature: (featureId, dto) =>
          mutate(
            (dmId) => treeUpdateFeature<BackgroundDTO>(campaignId, dmId, root, featureId, dto),
            "Failed to save feature.",
          ),
        deleteFeature: (featureId) =>
          mutate(
            (dmId) => treeDeleteFeature<BackgroundDTO>(campaignId, dmId, root, featureId),
            "Failed to delete feature.",
          ),
        createOption: (choiceId, dto) =>
          mutate(
            (dmId) => treeCreateOption<BackgroundDTO>(campaignId, dmId, root, choiceId, dto),
            "Failed to create option.",
          ),
        createAction: (featureId, dto) =>
          mutate(
            (dmId) => treeCreateAction<BackgroundDTO>(campaignId, dmId, root, featureId, dto),
            "Failed to create action.",
          ),
        updateAction: (featureId, actionId, dto) =>
          mutate(
            (dmId) => treeUpdateAction<BackgroundDTO>(campaignId, dmId, root, featureId, actionId, dto),
            "Failed to save action.",
          ),
        deleteAction: (featureId, actionId) =>
          mutate(
            (dmId) => treeDeleteAction<BackgroundDTO>(campaignId, dmId, root, featureId, actionId),
            "Failed to delete action.",
          ),
        createPassive: (featureId, dto) =>
          mutate(
            (dmId) => treeCreatePassive<BackgroundDTO>(campaignId, dmId, root, featureId, dto),
            "Failed to create passive.",
          ),
        updatePassive: (featureId, passiveId, dto) =>
          mutate(
            (dmId) => treeUpdatePassive<BackgroundDTO>(campaignId, dmId, root, featureId, passiveId, dto),
            "Failed to save passive.",
          ),
        deletePassive: (featureId, passiveId) =>
          mutate(
            (dmId) => treeDeletePassive<BackgroundDTO>(campaignId, dmId, root, featureId, passiveId),
            "Failed to delete passive.",
          ),
        createEffect: (featureId, passiveId, dto) =>
          mutate(
            (dmId) => treeCreateEffect<BackgroundDTO>(campaignId, dmId, root, featureId, passiveId, dto),
            "Failed to create effect.",
          ),
        updateEffect: (featureId, passiveId, effectType, effectId, dto) =>
          mutate(
            (dmId) =>
              treeUpdateEffect<BackgroundDTO>(campaignId, dmId, root, featureId, passiveId, effectType, effectId, dto),
            "Failed to save effect.",
          ),
        deleteEffect: (featureId, passiveId, effectType, effectId) =>
          mutate(
            (dmId) =>
              treeDeleteEffect<BackgroundDTO>(campaignId, dmId, root, featureId, passiveId, effectType, effectId),
            "Failed to delete effect.",
          ),
      };
    },
    [campaignId, dmUserId, replaceBackground],
  );

  return {
    backgrounds,
    loading,
    error,
    selected,
    selectedLoading,
    selectedError,
    selectBackground,
    createBackground: createBackgroundFn,
    updateBackground: updateBackgroundFn,
    deleteBackground: deleteBackgroundFn,
    treeApiFor,
    items,
    itemsError,
    proficiencyLabels,
    skillDefinitions,
    spells,
    referenceError,
  };
}
