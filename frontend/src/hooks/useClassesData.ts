import { useCallback, useEffect, useState } from "react";
import {
  createAction,
  createClass,
  createEffect,
  createFeature,
  createOption,
  createPassive,
  deleteAction,
  deleteClass,
  deleteEffect,
  deleteFeature,
  deletePassive,
  getClasses,
  getErrorMessage,
  renameClass as renameClassRequest,
  setClassBudgets,
  setClassReplaces,
  copyClass as copyClassRequest,
  updateAction,
  updateEffect,
  updateFeature,
  updatePassive,
} from "@/services/classesService";
import { getSkillDefinitions } from "@/services/characterSheetService";
import { getSpells } from "@/services/spellsService";
import {
  ActionRequestDTO,
  ClassDTO,
  ClassSpellBudgetRowDTO,
  EffectRequestDTO,
  EffectType,
  FeatureRequestDTO,
  OptionRequestDTO,
  PassiveRequestDTO,
  SkillDefinitionDTO,
  SpellSummaryDTO,
  UpdateClassRequestDTO,
} from "@/types/ClassesTypes";
import { loadAuthData } from "@/utils/storage";

export interface UseClassesDataResult {
  classes: ClassDTO[];
  loading: boolean;
  error: string | null;
  selectedClassId: number | null;
  selectedClass: ClassDTO | null;
  selectClass: (classId: number | null) => void;
  createClass: (name: string) => Promise<void>;
  renameClass: (classId: number, name: string) => Promise<void>;
  updateClass: (classId: number, dto: UpdateClassRequestDTO) => Promise<void>;
  updateBudgets: (classId: number, rows: ClassSpellBudgetRowDTO[]) => Promise<void>;
  setReplaces: (classId: number, replacesClassId: number | null) => Promise<void>;
  copyClass: (classId: number) => Promise<ClassDTO>;
  deleteClass: (classId: number) => Promise<void>;
  createFeature: (classId: number, dto: FeatureRequestDTO) => Promise<void>;
  updateFeature: (
    classId: number,
    featureId: number,
    dto: FeatureRequestDTO,
  ) => Promise<void>;
  deleteFeature: (classId: number, featureId: number) => Promise<void>;
  createOption: (classId: number, choiceId: number, dto: OptionRequestDTO) => Promise<void>;
  createAction: (
    classId: number,
    featureId: number,
    dto: ActionRequestDTO,
  ) => Promise<void>;
  updateAction: (
    classId: number,
    featureId: number,
    actionId: number,
    dto: ActionRequestDTO,
  ) => Promise<void>;
  deleteAction: (
    classId: number,
    featureId: number,
    actionId: number,
  ) => Promise<void>;
  // Reference data for the Effect editor. A failure here is non-fatal:
  // the class tree still renders, only the pickers/summaries degrade.
  skillDefinitions: SkillDefinitionDTO[];
  spells: SpellSummaryDTO[];
  referenceError: string | null;
  createPassive: (
    classId: number,
    featureId: number,
    dto: PassiveRequestDTO,
  ) => Promise<void>;
  updatePassive: (
    classId: number,
    featureId: number,
    passiveId: number,
    dto: PassiveRequestDTO,
  ) => Promise<void>;
  deletePassive: (
    classId: number,
    featureId: number,
    passiveId: number,
  ) => Promise<void>;
  createEffect: (
    classId: number,
    featureId: number,
    passiveId: number,
    dto: EffectRequestDTO,
  ) => Promise<void>;
  updateEffect: (
    classId: number,
    featureId: number,
    passiveId: number,
    effectType: EffectType,
    effectId: number,
    dto: EffectRequestDTO,
  ) => Promise<void>;
  deleteEffect: (
    classId: number,
    featureId: number,
    passiveId: number,
    effectType: EffectType,
    effectId: number,
  ) => Promise<void>;
}

export function useClassesData(campaignId: number): UseClassesDataResult {
  const [dmUserId, setDmUserId] = useState<number | null>(null);
  const [classes, setClasses] = useState<ClassDTO[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [selectedClassId, setSelectedClassId] = useState<number | null>(null);
  const [skillDefinitions, setSkillDefinitions] = useState<SkillDefinitionDTO[]>([]);
  const [spells, setSpells] = useState<SpellSummaryDTO[]>([]);
  const [referenceError, setReferenceError] = useState<string | null>(null);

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
        const result = await getClasses(campaignId, auth.id);
        if (cancelled) return;
        setClasses(result);
      } catch (err) {
        if (cancelled) return;
        console.error("Failed to load classes:", err);
        setError(getErrorMessage(err, "Failed to load classes."));
      } finally {
        if (!cancelled) setLoading(false);
      }
    }

    // The full spell list is loaded once (unfiltered) because it serves two
    // purposes: the Effect editor's spell picker filters it client-side, and
    // SpellEffect rows need it to show a name -- the BE only returns spellId.
    async function loadReferenceData(userId: number) {
      setReferenceError(null);
      try {
        const [skills, spellList] = await Promise.all([
          getSkillDefinitions(),
          getSpells(campaignId, userId),
        ]);
        if (cancelled) return;
        setSkillDefinitions(skills);
        setSpells(spellList);
      } catch (err) {
        if (cancelled) return;
        console.error("Failed to load spells/skills:", err);
        setReferenceError("Failed to load spells and skills.");
      }
    }

    load();

    return () => {
      cancelled = true;
    };
  }, [campaignId]);

  const selectClass = useCallback((classId: number | null) => {
    setSelectedClassId(classId);
  }, []);

  function replaceClass(updated: ClassDTO) {
    setClasses((prev) =>
      prev.map((c) => (c.id === updated.id ? updated : c)),
    );
  }

  const createClassFn = useCallback(
    async (name: string) => {
      if (dmUserId === null) return;
      try {
        const created = await createClass(campaignId, dmUserId, { name });
        setClasses((prev) => [...prev, created]);
        setSelectedClassId(created.id);
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to create class."));
      }
    },
    [campaignId, dmUserId],
  );

  const renameClassFn = useCallback(
    async (classId: number, name: string) => {
      if (dmUserId === null) return;
      try {
        const updated = await renameClassRequest(campaignId, dmUserId, classId, { name });
        replaceClass(updated);
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to rename class."));
      }
    },
    [campaignId, dmUserId],
  );

  // Reuses the same PUT the rename flow uses -- the backend's contract is a
  // partial update keyed on whatever fields the caller includes.
  const updateClassFn = useCallback(
    async (classId: number, dto: UpdateClassRequestDTO) => {
      if (dmUserId === null) return;
      try {
        const updated = await renameClassRequest(campaignId, dmUserId, classId, dto);
        replaceClass(updated);
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to save class rules."));
      }
    },
    [campaignId, dmUserId],
  );

  // The budgets PUT returns the full updated class.
  const updateBudgetsFn = useCallback(
    async (classId: number, rows: ClassSpellBudgetRowDTO[]) => {
      if (dmUserId === null) return;
      try {
        const updated = await setClassBudgets(campaignId, dmUserId, classId, rows);
        replaceClass(updated);
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to save budgets."));
      }
    },
    [campaignId, dmUserId],
  );

  const setReplacesFn = useCallback(
    async (classId: number, replacesClassId: number | null) => {
      if (dmUserId === null) return;
      try {
        const updated = await setClassReplaces(campaignId, dmUserId, classId, replacesClassId);
        replaceClass(updated);
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to save replaced class."));
      }
    },
    [campaignId, dmUserId],
  );

  // Returns the copy so the caller can select it and check whether it
  // actually took over the source's replacement (replacesClassId is null
  // when another class in the campaign already replaces the source).
  const copyClassFn = useCallback(
    async (classId: number): Promise<ClassDTO> => {
      if (dmUserId === null) throw new Error("Failed to copy class.");
      try {
        const copy = await copyClassRequest(campaignId, dmUserId, classId);
        setClasses((prev) => [...prev, copy]);
        return copy;
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to copy class."));
      }
    },
    [campaignId, dmUserId],
  );

  const deleteClassFn = useCallback(
    async (classId: number) => {
      if (dmUserId === null) return;
      try {
        await deleteClass(campaignId, dmUserId, classId);
        setClasses((prev) => prev.filter((c) => c.id !== classId));
        setSelectedClassId((prev) => (prev === classId ? null : prev));
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to delete class."));
      }
    },
    [campaignId, dmUserId],
  );

  const createFeatureFn = useCallback(
    async (classId: number, dto: FeatureRequestDTO) => {
      if (dmUserId === null) return;
      try {
        const updated = await createFeature(campaignId, dmUserId, classId, dto);
        replaceClass(updated);
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to create feature."));
      }
    },
    [campaignId, dmUserId],
  );

  const updateFeatureFn = useCallback(
    async (classId: number, featureId: number, dto: FeatureRequestDTO) => {
      if (dmUserId === null) return;
      try {
        const updated = await updateFeature(campaignId, dmUserId, classId, featureId, dto);
        replaceClass(updated);
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to save feature."));
      }
    },
    [campaignId, dmUserId],
  );

  const deleteFeatureFn = useCallback(
    async (classId: number, featureId: number) => {
      if (dmUserId === null) return;
      try {
        const updated = await deleteFeature(campaignId, dmUserId, classId, featureId);
        replaceClass(updated);
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to delete feature."));
      }
    },
    [campaignId, dmUserId],
  );

  const createOptionFn = useCallback(
    async (classId: number, choiceId: number, dto: OptionRequestDTO) => {
      if (dmUserId === null) return;
      try {
        const updated = await createOption(campaignId, dmUserId, classId, choiceId, dto);
        replaceClass(updated);
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to create option."));
      }
    },
    [campaignId, dmUserId],
  );

  const createActionFn = useCallback(
    async (classId: number, featureId: number, dto: ActionRequestDTO) => {
      if (dmUserId === null) return;
      try {
        const updated = await createAction(campaignId, dmUserId, classId, featureId, dto);
        replaceClass(updated);
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to create action."));
      }
    },
    [campaignId, dmUserId],
  );

  const updateActionFn = useCallback(
    async (classId: number, featureId: number, actionId: number, dto: ActionRequestDTO) => {
      if (dmUserId === null) return;
      try {
        const updated = await updateAction(campaignId, dmUserId, classId, featureId, actionId, dto);
        replaceClass(updated);
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to save action."));
      }
    },
    [campaignId, dmUserId],
  );

  const deleteActionFn = useCallback(
    async (classId: number, featureId: number, actionId: number) => {
      if (dmUserId === null) return;
      try {
        const updated = await deleteAction(campaignId, dmUserId, classId, featureId, actionId);
        replaceClass(updated);
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to delete action."));
      }
    },
    [campaignId, dmUserId],
  );

  const createPassiveFn = useCallback(
    async (classId: number, featureId: number, dto: PassiveRequestDTO) => {
      if (dmUserId === null) return;
      try {
        const updated = await createPassive(campaignId, dmUserId, classId, featureId, dto);
        replaceClass(updated);
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to create passive."));
      }
    },
    [campaignId, dmUserId],
  );

  const updatePassiveFn = useCallback(
    async (classId: number, featureId: number, passiveId: number, dto: PassiveRequestDTO) => {
      if (dmUserId === null) return;
      try {
        const updated = await updatePassive(campaignId, dmUserId, classId, featureId, passiveId, dto);
        replaceClass(updated);
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to save passive."));
      }
    },
    [campaignId, dmUserId],
  );

  const deletePassiveFn = useCallback(
    async (classId: number, featureId: number, passiveId: number) => {
      if (dmUserId === null) return;
      try {
        const updated = await deletePassive(campaignId, dmUserId, classId, featureId, passiveId);
        replaceClass(updated);
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to delete passive."));
      }
    },
    [campaignId, dmUserId],
  );

  const createEffectFn = useCallback(
    async (classId: number, featureId: number, passiveId: number, dto: EffectRequestDTO) => {
      if (dmUserId === null) return;
      try {
        const updated = await createEffect(campaignId, dmUserId, classId, featureId, passiveId, dto);
        replaceClass(updated);
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to create effect."));
      }
    },
    [campaignId, dmUserId],
  );

  const updateEffectFn = useCallback(
    async (
      classId: number,
      featureId: number,
      passiveId: number,
      effectType: EffectType,
      effectId: number,
      dto: EffectRequestDTO,
    ) => {
      if (dmUserId === null) return;
      try {
        const updated = await updateEffect(
          campaignId, dmUserId, classId, featureId, passiveId, effectType, effectId, dto,
        );
        replaceClass(updated);
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to save effect."));
      }
    },
    [campaignId, dmUserId],
  );

  const deleteEffectFn = useCallback(
    async (
      classId: number,
      featureId: number,
      passiveId: number,
      effectType: EffectType,
      effectId: number,
    ) => {
      if (dmUserId === null) return;
      try {
        const updated = await deleteEffect(
          campaignId, dmUserId, classId, featureId, passiveId, effectType, effectId,
        );
        replaceClass(updated);
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to delete effect."));
      }
    },
    [campaignId, dmUserId],
  );

  const selectedClass =
    selectedClassId === null
      ? null
      : classes.find((c) => c.id === selectedClassId) ?? null;

  return {
    classes,
    loading,
    error,
    selectedClassId,
    selectedClass,
    selectClass,
    createClass: createClassFn,
    renameClass: renameClassFn,
    updateClass: updateClassFn,
    updateBudgets: updateBudgetsFn,
    setReplaces: setReplacesFn,
    copyClass: copyClassFn,
    deleteClass: deleteClassFn,
    createFeature: createFeatureFn,
    updateFeature: updateFeatureFn,
    deleteFeature: deleteFeatureFn,
    createOption: createOptionFn,
    createAction: createActionFn,
    updateAction: updateActionFn,
    deleteAction: deleteActionFn,
    skillDefinitions,
    spells,
    referenceError,
    createPassive: createPassiveFn,
    updatePassive: updatePassiveFn,
    deletePassive: deletePassiveFn,
    createEffect: createEffectFn,
    updateEffect: updateEffectFn,
    deleteEffect: deleteEffectFn,
  };
}
