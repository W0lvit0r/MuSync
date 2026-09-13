import { useCallback, useEffect, useState } from "react";
import {
  createAction,
  createClass,
  createFeature,
  deleteAction,
  deleteClass,
  deleteFeature,
  getClasses,
  getErrorMessage,
  renameClass as renameClassRequest,
  updateAction,
  updateFeature,
} from "@/services/classesService";
import {
  ActionRequestDTO,
  ClassDTO,
  FeatureRequestDTO,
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
  deleteClass: (classId: number) => Promise<void>;
  createFeature: (classId: number, dto: FeatureRequestDTO) => Promise<void>;
  updateFeature: (
    classId: number,
    featureId: number,
    dto: FeatureRequestDTO,
  ) => Promise<void>;
  deleteFeature: (classId: number, featureId: number) => Promise<void>;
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
}

export function useClassesData(campaignId: number): UseClassesDataResult {
  const [dmUserId, setDmUserId] = useState<number | null>(null);
  const [classes, setClasses] = useState<ClassDTO[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [selectedClassId, setSelectedClassId] = useState<number | null>(null);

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
    deleteClass: deleteClassFn,
    createFeature: createFeatureFn,
    updateFeature: updateFeatureFn,
    deleteFeature: deleteFeatureFn,
    createAction: createActionFn,
    updateAction: updateActionFn,
    deleteAction: deleteActionFn,
  };
}
