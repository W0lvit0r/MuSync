import { useCallback, useEffect, useRef, useState } from "react";
import {
  createFeat as createFeatRequest,
  deleteFeat as deleteFeatRequest,
  getFeat,
  getFeats,
  updateFeat as updateFeatRequest,
} from "@/services/featsService";
import {
  FeatureTreeRoot,
  treeCreateAction,
  treeCreateEffect,
  treeCreateFeature,
  treeCreateOption,
  treeCreatePassive,
  treeCreateSelection,
  treeDeleteAction,
  treeDeleteEffect,
  treeDeleteFeature,
  treeDeletePassive,
  treeUpdateAction,
  treeUpdateEffect,
  treeUpdateFeature,
  treeUpdatePassive,
} from "@/services/featureTreeService";
import { getClasses, getErrorMessage } from "@/services/classesService";
import { getProficiencyLabels, getSkillDefinitions } from "@/services/characterSheetService";
import { getSpells } from "@/services/spellsService";
import { ProficiencyLabelsDTO } from "@/types/CharacterSheetTypes";
import { FeatureRequestDTO, SkillDefinitionDTO, SpellSummaryDTO } from "@/types/ClassesTypes";
import { FeatDTO, FeatRequestDTO, FeatSummaryDTO, SelectionClassOption, toFeatSummary } from "@/types/FeatsTypes";
import type { FeatureTreeApi } from "@/pages/DmSpace/FeatureTree";
import { loadAuthData } from "@/utils/storage";

export type FeatTreeApi = FeatureTreeApi & {
  createFeature: (dto: FeatureRequestDTO) => Promise<void>;
  createSelection: (optionId: number, dto: FeatureRequestDTO) => Promise<void>;
};

export interface UseFeatsDataResult {
  feats: FeatSummaryDTO[];
  loading: boolean;
  error: string | null;
  selected: FeatDTO | null;
  selectedLoading: boolean;
  selectedError: string | null;
  selectFeat: (featId: number | null) => Promise<void>;
  createFeat: (dto: FeatRequestDTO) => Promise<FeatDTO>;
  updateFeat: (featId: number, dto: FeatRequestDTO) => Promise<void>;
  deleteFeat: (featId: number) => Promise<void>;
  treeApiFor: (featId: number) => FeatTreeApi;
  classes: SelectionClassOption[];
  proficiencyLabels: ProficiencyLabelsDTO | null;
  skillDefinitions: SkillDefinitionDTO[];
  spells: SpellSummaryDTO[];
  referenceError: string | null;
}

export function useFeatsData(campaignId: number): UseFeatsDataResult {
  const [dmUserId, setDmUserId] = useState<number | null>(null);
  const [feats, setFeats] = useState<FeatSummaryDTO[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [selected, setSelected] = useState<FeatDTO | null>(null);
  const [selectedLoading, setSelectedLoading] = useState(false);
  const [selectedError, setSelectedError] = useState<string | null>(null);
  const [classes, setClasses] = useState<SelectionClassOption[]>([]);
  const [proficiencyLabels, setProficiencyLabels] = useState<ProficiencyLabelsDTO | null>(null);
  const [skillDefinitions, setSkillDefinitions] = useState<SkillDefinitionDTO[]>([]);
  const [spells, setSpells] = useState<SpellSummaryDTO[]>([]);
  const [referenceError, setReferenceError] = useState<string | null>(null);
  // Only the latest selectFeat call may set the detail (fast clicking).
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
      loadReferenceData(auth.id);
      try {
        const result = await getFeats(campaignId, auth.id);
        if (!cancelled) setFeats(result);
      } catch (err) {
        if (cancelled) return;
        console.error("Failed to load feats:", err);
        setError(getErrorMessage(err, "Failed to load feats."));
      } finally {
        if (!cancelled) setLoading(false);
      }
    }

    // The Effect editor needs skills and spells, the SPELLS Selection editor
    // the classes (D7), the PROFICIENCY prerequisite the proficiency names (D9).
    async function loadReferenceData(userId: number) {
      setReferenceError(null);
      try {
        const [skills, spellList, classList, labels] = await Promise.all([
          getSkillDefinitions(),
          getSpells(campaignId, userId),
          getClasses(campaignId, userId),
          getProficiencyLabels(),
        ]);
        if (cancelled) return;
        setSkillDefinitions(skills);
        setSpells(spellList);
        setClasses(classList.map((c) => ({ id: c.id, name: c.name })));
        setProficiencyLabels(labels);
      } catch (err) {
        if (cancelled) return;
        console.error("Failed to load feat reference data:", err);
        setReferenceError("Failed to load spells, skills, classes and proficiencies.");
      }
    }

    load();
    return () => {
      cancelled = true;
    };
  }, [campaignId]);

  // A mutation's FeatDTO replaces the detail and refreshes its list entry.
  const replaceFeat = useCallback((updated: FeatDTO) => {
    setSelected((prev) => (prev !== null && prev.id === updated.id ? updated : prev));
    setFeats((prev) => prev.map((f) => (f.id === updated.id ? toFeatSummary(updated) : f)));
  }, []);

  const selectFeat = useCallback(
    async (featId: number | null) => {
      const seq = ++selectSeq.current;
      setSelectedError(null);
      if (featId === null || dmUserId === null) {
        setSelected(null);
        setSelectedLoading(false);
        return;
      }
      setSelectedLoading(true);
      try {
        const feat = await getFeat(campaignId, dmUserId, featId);
        if (seq === selectSeq.current) setSelected(feat);
      } catch (err) {
        if (seq !== selectSeq.current) return;
        setSelected(null);
        setSelectedError(getErrorMessage(err, "Failed to load feat."));
      } finally {
        if (seq === selectSeq.current) setSelectedLoading(false);
      }
    },
    [campaignId, dmUserId],
  );

  const createFeatFn = useCallback(
    async (dto: FeatRequestDTO): Promise<FeatDTO> => {
      if (dmUserId === null) throw new Error("Failed to create feat.");
      let created: FeatDTO;
      try {
        created = await createFeatRequest(campaignId, dmUserId, dto);
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to create feat."));
      }
      selectSeq.current++;
      setFeats((prev) => [...prev, toFeatSummary(created)]);
      setSelected(created);
      setSelectedError(null);
      setSelectedLoading(false);
      return created;
    },
    [campaignId, dmUserId],
  );

  const updateFeatFn = useCallback(
    async (featId: number, dto: FeatRequestDTO) => {
      if (dmUserId === null) return;
      try {
        replaceFeat(await updateFeatRequest(campaignId, dmUserId, featId, dto));
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to save feat."));
      }
    },
    [campaignId, dmUserId, replaceFeat],
  );

  const deleteFeatFn = useCallback(
    async (featId: number) => {
      if (dmUserId === null) return;
      try {
        await deleteFeatRequest(campaignId, dmUserId, featId);
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to delete feat."));
      }
      setFeats((prev) => prev.filter((f) => f.id !== featId));
      setSelected((prev) => (prev !== null && prev.id === featId ? null : prev));
    },
    [campaignId, dmUserId],
  );

  const treeApiFor = useCallback(
    (featId: number): FeatTreeApi => {
      const root: FeatureTreeRoot = { kind: "feat", id: featId };

      async function mutate(call: (dmId: number) => Promise<FeatDTO>, fallback: string): Promise<void> {
        if (dmUserId === null) return;
        try {
          replaceFeat(await call(dmUserId));
        } catch (err) {
          throw new Error(getErrorMessage(err, fallback));
        }
      }

      return {
        createFeature: (dto) =>
          mutate((dmId) => treeCreateFeature<FeatDTO>(campaignId, dmId, root, dto), "Failed to create feature."),
        createSelection: (optionId, dto) =>
          mutate(
            (dmId) => treeCreateSelection<FeatDTO>(campaignId, dmId, root, optionId, dto),
            "Failed to create selection.",
          ),
        updateFeature: (featureId, dto) =>
          mutate((dmId) => treeUpdateFeature<FeatDTO>(campaignId, dmId, root, featureId, dto), "Failed to save feature."),
        deleteFeature: (featureId) =>
          mutate((dmId) => treeDeleteFeature<FeatDTO>(campaignId, dmId, root, featureId), "Failed to delete feature."),
        createOption: (choiceId, dto) =>
          mutate((dmId) => treeCreateOption<FeatDTO>(campaignId, dmId, root, choiceId, dto), "Failed to create option."),
        createAction: (featureId, dto) =>
          mutate((dmId) => treeCreateAction<FeatDTO>(campaignId, dmId, root, featureId, dto), "Failed to create action."),
        updateAction: (featureId, actionId, dto) =>
          mutate(
            (dmId) => treeUpdateAction<FeatDTO>(campaignId, dmId, root, featureId, actionId, dto),
            "Failed to save action.",
          ),
        deleteAction: (featureId, actionId) =>
          mutate(
            (dmId) => treeDeleteAction<FeatDTO>(campaignId, dmId, root, featureId, actionId),
            "Failed to delete action.",
          ),
        createPassive: (featureId, dto) =>
          mutate((dmId) => treeCreatePassive<FeatDTO>(campaignId, dmId, root, featureId, dto), "Failed to create passive."),
        updatePassive: (featureId, passiveId, dto) =>
          mutate(
            (dmId) => treeUpdatePassive<FeatDTO>(campaignId, dmId, root, featureId, passiveId, dto),
            "Failed to save passive.",
          ),
        deletePassive: (featureId, passiveId) =>
          mutate(
            (dmId) => treeDeletePassive<FeatDTO>(campaignId, dmId, root, featureId, passiveId),
            "Failed to delete passive.",
          ),
        createEffect: (featureId, passiveId, dto) =>
          mutate(
            (dmId) => treeCreateEffect<FeatDTO>(campaignId, dmId, root, featureId, passiveId, dto),
            "Failed to create effect.",
          ),
        updateEffect: (featureId, passiveId, effectType, effectId, dto) =>
          mutate(
            (dmId) =>
              treeUpdateEffect<FeatDTO>(campaignId, dmId, root, featureId, passiveId, effectType, effectId, dto),
            "Failed to save effect.",
          ),
        deleteEffect: (featureId, passiveId, effectType, effectId) =>
          mutate(
            (dmId) => treeDeleteEffect<FeatDTO>(campaignId, dmId, root, featureId, passiveId, effectType, effectId),
            "Failed to delete effect.",
          ),
      };
    },
    [campaignId, dmUserId, replaceFeat],
  );

  return {
    feats,
    loading,
    error,
    selected,
    selectedLoading,
    selectedError,
    selectFeat,
    createFeat: createFeatFn,
    updateFeat: updateFeatFn,
    deleteFeat: deleteFeatFn,
    treeApiFor,
    classes,
    proficiencyLabels,
    skillDefinitions,
    spells,
    referenceError,
  };
}
