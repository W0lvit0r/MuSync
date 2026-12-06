import { useCallback, useEffect, useState } from "react";
import {
  clearSubclassCasterProgression as clearSubclassCasterProgressionRequest,
  createSubclass as createSubclassRequest,
  createSubclassAction,
  createSubclassEffect,
  createSubclassFeature,
  createSubclassOption,
  createSubclassPassive,
  deleteSubclass as deleteSubclassRequest,
  deleteSubclassAction,
  deleteSubclassEffect,
  deleteSubclassFeature,
  deleteSubclassPassive,
  getSubclass as getSubclassRequest,
  getSubclassGroups,
  renameSubclass as renameSubclassRequest,
  setSubclassBudgets as setSubclassBudgetsRequest,
  setSubclassSpellcastingAbility as setSubclassSpellcastingAbilityRequest,
  setSubclassSpellList as setSubclassSpellListRequest,
  updateSubclassAction,
  updateSubclassEffect,
  updateSubclassFeature,
  updateSubclassPassive,
} from "@/services/subclassesService";
import { getClasses, getErrorMessage } from "@/services/classesService";
import { getSkillDefinitions } from "@/services/characterSheetService";
import { getSpells } from "@/services/spellsService";
import type { SelectionClassOption } from "@/types/FeatsTypes";
import {
  CasterProgression,
  ClassDTO,
  ClassSpellBudgetRowDTO,
  FeatureRequestDTO,
  MainAbility,
  SkillDefinitionDTO,
  SpellSummaryDTO,
  SubclassDTO,
  SubclassGroupDTO,
} from "@/types/ClassesTypes";
import type { FeatureTreeApi } from "@/pages/DmSpace/FeatureTree";
import { loadAuthData } from "@/utils/storage";

export type SubclassTreeApi = FeatureTreeApi & {
  createFeature: (dto: FeatureRequestDTO) => Promise<void>;
};

export interface UseSubclassesDataResult {
  groups: SubclassGroupDTO[];
  loading: boolean;
  error: string | null;
  reload: () => Promise<void>;
  createSubclass: (
    classId: number,
    name: string,
    casterProgression?: CasterProgression | null,
  ) => Promise<SubclassDTO>;
  renameSubclass: (subclassId: number, name: string) => Promise<void>;
  deleteSubclass: (subclassId: number) => Promise<void>;
  treeApiFor: (subclassId: number) => SubclassTreeApi;
  // Reference data for the Effect editor; a failure here is non-fatal.
  skillDefinitions: SkillDefinitionDTO[];
  spells: SpellSummaryDTO[];
  // B3a: the classes a SPELLS Selection on a subclass feature can name.
  spellClasses: SelectionClassOption[];
  referenceError: string | null;
  // Sets/clears a subclass's own casterProgression override (Task 7). Both
  // replace the subclass in every group it appears in, same as
  // renameSubclass -- see replaceSubclass.
  setCasterProgression: (subclassId: number, casterProgression: CasterProgression) => Promise<void>;
  clearCasterProgression: (subclassId: number) => Promise<void>;
  // PUTs the subclass's own spellcasting ability. Only the clear-progression
  // DELETE route can clear it again (the backend resets both together).
  setSpellcastingAbility: (subclassId: number, ability: MainAbility) => Promise<void>;
  // Names the class whose spell list a casting subclass uses; null clears a
  // stored one (and does nothing when there is none).
  setSpellListClass: (subclassId: number, classId: number | null) => Promise<void>;
  // getSubclassGroups never carries a subclass's real budget rows (the
  // backend only attaches them to the single-subclass GET and the budgets
  // PUT response), so callers that need to show them fetch on demand and
  // read the result from this cache, keyed by subclassId.
  subclassBudgets: Record<number, ClassSpellBudgetRowDTO[]>;
  // A load failure's message, keyed by subclassId -- absent/null once a
  // load has succeeded. A consumer's "may this subclass save its budgets?"
  // gate is `subclassId in subclassBudgets`, which a failed load must never
  // satisfy (see loadSubclassBudgets), so this is the only way a UI learns
  // the fetch failed instead of just staying silently blank forever.
  subclassBudgetsError: Record<number, string | null>;
  loadSubclassBudgets: (subclassId: number) => Promise<void>;
  setSubclassBudgets: (subclassId: number, rows: ClassSpellBudgetRowDTO[]) => Promise<void>;
}

export interface UseSubclassesDataOptions {
  // Off where the caller already has the skills and spells (the Classes
  // view gets them from useClassesData): the reference fields then stay empty.
  referenceData?: boolean;
}

export function useSubclassesData(
  campaignId: number,
  { referenceData = true }: UseSubclassesDataOptions = {},
): UseSubclassesDataResult {
  const [dmUserId, setDmUserId] = useState<number | null>(null);
  const [groups, setGroups] = useState<SubclassGroupDTO[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [skillDefinitions, setSkillDefinitions] = useState<SkillDefinitionDTO[]>([]);
  const [spells, setSpells] = useState<SpellSummaryDTO[]>([]);
  const [spellClasses, setSpellClasses] = useState<SelectionClassOption[]>([]);
  const [referenceError, setReferenceError] = useState<string | null>(null);
  const [subclassBudgets, setSubclassBudgetsState] = useState<
    Record<number, ClassSpellBudgetRowDTO[]>
  >({});
  const [subclassBudgetsError, setSubclassBudgetsErrorState] = useState<
    Record<number, string | null>
  >({});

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
      if (referenceData) loadReferenceData(auth.id);
      try {
        const result = await getSubclassGroups(campaignId, auth.id);
        if (cancelled) return;
        setGroups(result);
      } catch (err) {
        if (cancelled) return;
        console.error("Failed to load subclasses:", err);
        setError(getErrorMessage(err, "Failed to load subclasses."));
      } finally {
        if (!cancelled) setLoading(false);
      }
    }

    // Same as useClassesData: the full spell list serves both the Effect
    // editor's picker and the SpellEffect rows' names.
    async function loadReferenceData(userId: number) {
      setReferenceError(null);
      try {
        const [skills, spellList, classList] = await Promise.all([
          getSkillDefinitions(),
          getSpells(campaignId, userId),
          // The SPELLS Selection's class picker; a failure leaves it empty.
          getClasses(campaignId, userId).catch((): ClassDTO[] => []),
        ]);
        if (cancelled) return;
        setSkillDefinitions(skills);
        setSpells(spellList);
        setSpellClasses(classList.map((c) => ({ id: c.id, name: c.name })));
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
  }, [campaignId, referenceData]);

  // Re-fetches without toggling `loading`, so an open view (and any modal
  // awaiting this call) stays mounted.
  const reload = useCallback(async () => {
    if (dmUserId === null) return;
    try {
      const result = await getSubclassGroups(campaignId, dmUserId);
      setGroups(result);
      setError(null);
    } catch (err) {
      console.error("Failed to load subclasses:", err);
      setError(getErrorMessage(err, "Failed to load subclasses."));
    }
  }, [campaignId, dmUserId]);

  // The same subclass can appear in two groups (its own, and inherited in a
  // replacing class's group), so every occurrence is replaced, each keeping
  // its own `inherited` flag.
  function replaceSubclass(updated: SubclassDTO) {
    setGroups((prev) =>
      prev.map((group) => ({
        ...group,
        subclasses: group.subclasses.map((s) =>
          s.id === updated.id ? { ...updated, inherited: s.inherited } : s,
        ),
      })),
    );
  }

  // createSubclass and deleteSubclass reload instead of patching locally: a
  // subclass can appear in two groups, and a reload is simply correct.
  // casterProgression is omitted from the request entirely when the caller
  // doesn't pass it (undefined) -- only an explicit call (including an
  // explicit null, "no override") puts the key on the wire.
  const createSubclassFn = useCallback(
    async (
      classId: number,
      name: string,
      casterProgression?: CasterProgression | null,
    ): Promise<SubclassDTO> => {
      if (dmUserId === null) throw new Error("Failed to create subclass.");
      let created: SubclassDTO;
      try {
        created = await createSubclassRequest(campaignId, dmUserId, {
          classId,
          name,
          ...(casterProgression !== undefined ? { casterProgression } : {}),
        });
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to create subclass."));
      }
      await reload();
      return created;
    },
    [campaignId, dmUserId, reload],
  );

  const renameSubclassFn = useCallback(
    async (subclassId: number, name: string) => {
      if (dmUserId === null) return;
      try {
        const updated = await renameSubclassRequest(campaignId, dmUserId, subclassId, name);
        replaceSubclass(updated);
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to rename subclass."));
      }
    },
    [campaignId, dmUserId],
  );

  const deleteSubclassFn = useCallback(
    async (subclassId: number) => {
      if (dmUserId === null) return;
      try {
        await deleteSubclassRequest(campaignId, dmUserId, subclassId);
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to delete subclass."));
      }
      await reload();
    },
    [campaignId, dmUserId, reload],
  );

  // Looks up the subclass's current name across every group (the same
  // subclass can appear twice) so the PUT can send it explicitly, since the
  // backend's rename PUT requires name and only treats a present-but-null
  // casterProgression as "unchanged."
  const setCasterProgressionFn = useCallback(
    async (subclassId: number, casterProgression: CasterProgression) => {
      if (dmUserId === null) return;
      let current: SubclassDTO | undefined;
      for (const group of groups) {
        current = group.subclasses.find((s) => s.id === subclassId);
        if (current) break;
      }
      if (!current) return;
      try {
        const updated = await renameSubclassRequest(
          campaignId, dmUserId, subclassId, current.name, casterProgression,
        );
        replaceSubclass(updated);
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to save caster progression."));
      }
    },
    [campaignId, dmUserId, groups],
  );

  const setSpellcastingAbilityFn = useCallback(
    async (subclassId: number, ability: MainAbility) => {
      if (dmUserId === null) return;
      let current: SubclassDTO | undefined;
      for (const group of groups) {
        current = group.subclasses.find((s) => s.id === subclassId);
        if (current) break;
      }
      if (!current) return;
      try {
        const updated = await setSubclassSpellcastingAbilityRequest(
          campaignId, dmUserId, subclassId, current.name, ability,
        );
        replaceSubclass(updated);
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to save spellcasting ability."));
      }
    },
    [campaignId, dmUserId, groups],
  );

  const setSpellListClassFn = useCallback(
    async (subclassId: number, classId: number | null) => {
      if (dmUserId === null) return;
      let current: SubclassDTO | undefined;
      for (const group of groups) {
        current = group.subclasses.find((s) => s.id === subclassId);
        if (current) break;
      }
      if (!current) return;
      if (classId === null && (current.spellListClassId ?? null) === null) return;
      try {
        const updated = await setSubclassSpellListRequest(
          campaignId, dmUserId, subclassId, current.name, classId,
        );
        replaceSubclass(updated);
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to save spell list."));
      }
    },
    [campaignId, dmUserId, groups],
  );

  const clearCasterProgressionFn = useCallback(
    async (subclassId: number) => {
      if (dmUserId === null) return;
      try {
        const updated = await clearSubclassCasterProgressionRequest(campaignId, dmUserId, subclassId);
        replaceSubclass(updated);
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to clear caster progression."));
      }
    },
    [campaignId, dmUserId],
  );

  // Non-fatal to the rest of the page on failure, but critically: the
  // subclassId must NOT be added to subclassBudgets on failure. A consumer
  // gates "may this subclass save its budgets?" on `subclassId in
  // subclassBudgets` -- if a failed load left a stale/blank [] in the
  // cache, a Save click would PUT that [] and the backend would delete
  // every row the subclass actually has stored. The error is recorded
  // separately so a UI can show it (and offer a retry) instead of the
  // failure being silently swallowed.
  const loadSubclassBudgetsFn = useCallback(
    async (subclassId: number) => {
      if (dmUserId === null) return;
      try {
        const full = await getSubclassRequest(campaignId, dmUserId, subclassId);
        setSubclassBudgetsState((prev) => ({ ...prev, [subclassId]: full.budgets ?? [] }));
        setSubclassBudgetsErrorState((prev) => ({ ...prev, [subclassId]: null }));
      } catch (err) {
        console.error("Failed to load subclass budgets:", err);
        setSubclassBudgetsErrorState((prev) => ({
          ...prev,
          [subclassId]: getErrorMessage(err, "Failed to load spell budgets."),
        }));
      }
    },
    [campaignId, dmUserId],
  );

  // The budgets PUT returns the full updated subclass with its real rows,
  // so this both replaces the subclass (for casterProgression/features
  // consumers) and refreshes the budgets cache from the same response.
  const setSubclassBudgetsFn = useCallback(
    async (subclassId: number, rows: ClassSpellBudgetRowDTO[]) => {
      if (dmUserId === null) return;
      try {
        const updated = await setSubclassBudgetsRequest(campaignId, dmUserId, subclassId, rows);
        replaceSubclass(updated);
        setSubclassBudgetsState((prev) => ({ ...prev, [subclassId]: updated.budgets ?? [] }));
        setSubclassBudgetsErrorState((prev) => ({ ...prev, [subclassId]: null }));
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to save budgets."));
      }
    },
    [campaignId, dmUserId],
  );

  const treeApiFor = useCallback(
    (subclassId: number): SubclassTreeApi => {
      async function mutate(
        call: (dmId: number) => Promise<SubclassDTO>,
        fallback: string,
      ): Promise<void> {
        if (dmUserId === null) return;
        try {
          replaceSubclass(await call(dmUserId));
        } catch (err) {
          throw new Error(getErrorMessage(err, fallback));
        }
      }

      return {
        createFeature: (dto) =>
          mutate(
            (dmId) => createSubclassFeature(campaignId, dmId, subclassId, dto),
            "Failed to create feature.",
          ),
        updateFeature: (featureId, dto) =>
          mutate(
            (dmId) => updateSubclassFeature(campaignId, dmId, subclassId, featureId, dto),
            "Failed to save feature.",
          ),
        deleteFeature: (featureId) =>
          mutate(
            (dmId) => deleteSubclassFeature(campaignId, dmId, subclassId, featureId),
            "Failed to delete feature.",
          ),
        createOption: (choiceId, dto) =>
          mutate(
            (dmId) => createSubclassOption(campaignId, dmId, subclassId, choiceId, dto),
            "Failed to create option.",
          ),
        createAction: (featureId, dto) =>
          mutate(
            (dmId) => createSubclassAction(campaignId, dmId, subclassId, featureId, dto),
            "Failed to create action.",
          ),
        updateAction: (featureId, actionId, dto) =>
          mutate(
            (dmId) =>
              updateSubclassAction(campaignId, dmId, subclassId, featureId, actionId, dto),
            "Failed to save action.",
          ),
        deleteAction: (featureId, actionId) =>
          mutate(
            (dmId) => deleteSubclassAction(campaignId, dmId, subclassId, featureId, actionId),
            "Failed to delete action.",
          ),
        createPassive: (featureId, dto) =>
          mutate(
            (dmId) => createSubclassPassive(campaignId, dmId, subclassId, featureId, dto),
            "Failed to create passive.",
          ),
        updatePassive: (featureId, passiveId, dto) =>
          mutate(
            (dmId) =>
              updateSubclassPassive(campaignId, dmId, subclassId, featureId, passiveId, dto),
            "Failed to save passive.",
          ),
        deletePassive: (featureId, passiveId) =>
          mutate(
            (dmId) =>
              deleteSubclassPassive(campaignId, dmId, subclassId, featureId, passiveId),
            "Failed to delete passive.",
          ),
        createEffect: (featureId, passiveId, dto) =>
          mutate(
            (dmId) =>
              createSubclassEffect(campaignId, dmId, subclassId, featureId, passiveId, dto),
            "Failed to create effect.",
          ),
        updateEffect: (featureId, passiveId, effectType, effectId, dto) =>
          mutate(
            (dmId) =>
              updateSubclassEffect(
                campaignId, dmId, subclassId, featureId, passiveId, effectType, effectId, dto,
              ),
            "Failed to save effect.",
          ),
        deleteEffect: (featureId, passiveId, effectType, effectId) =>
          mutate(
            (dmId) =>
              deleteSubclassEffect(
                campaignId, dmId, subclassId, featureId, passiveId, effectType, effectId,
              ),
            "Failed to delete effect.",
          ),
      };
    },
    [campaignId, dmUserId],
  );

  return {
    groups,
    loading,
    error,
    reload,
    createSubclass: createSubclassFn,
    renameSubclass: renameSubclassFn,
    deleteSubclass: deleteSubclassFn,
    treeApiFor,
    skillDefinitions,
    spells,
    spellClasses,
    referenceError,
    setCasterProgression: setCasterProgressionFn,
    clearCasterProgression: clearCasterProgressionFn,
    setSpellcastingAbility: setSpellcastingAbilityFn,
    setSpellListClass: setSpellListClassFn,
    subclassBudgets,
    subclassBudgetsError,
    loadSubclassBudgets: loadSubclassBudgetsFn,
    setSubclassBudgets: setSubclassBudgetsFn,
  };
}
