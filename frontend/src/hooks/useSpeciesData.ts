import { useCallback, useEffect, useState } from "react";
import {
  createSpecies as createSpeciesRequest,
  deleteSpecies as deleteSpeciesRequest,
  getSpeciesTree,
  updateSpecies as updateSpeciesRequest,
} from "@/services/speciesService";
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
import { getClasses, getErrorMessage } from "@/services/classesService";
import { getSkillDefinitions } from "@/services/characterSheetService";
import { getSpells } from "@/services/spellsService";
import { ClassDTO, FeatureRequestDTO, SkillDefinitionDTO, SpellSummaryDTO } from "@/types/ClassesTypes";
import type { SelectionClassOption } from "@/types/FeatsTypes";
import { SpeciesDTO, SpeciesRequestDTO } from "@/types/SpeciesTypes";
import type { FeatureTreeApi } from "@/pages/DmSpace/FeatureTree";
import { loadAuthData } from "@/utils/storage";

export type SpeciesTreeApi = FeatureTreeApi & {
  createFeature: (dto: FeatureRequestDTO) => Promise<void>;
};

export interface UseSpeciesDataResult {
  species: SpeciesDTO[];
  loading: boolean;
  error: string | null;
  reload: () => Promise<void>;
  createSpecies: (dto: SpeciesRequestDTO) => Promise<SpeciesDTO>;
  updateSpecies: (speciesId: number, dto: SpeciesRequestDTO) => Promise<void>;
  deleteSpecies: (speciesId: number) => Promise<void>;
  treeApiFor: (speciesId: number) => SpeciesTreeApi;
  skillDefinitions: SkillDefinitionDTO[];
  spells: SpellSummaryDTO[];
  // B3a: the classes a SPELLS Selection on a species feature can name.
  spellClasses: SelectionClassOption[];
  referenceError: string | null;
}

// Swaps one species wherever it sits: top level or under its parent.
function replaceInTree(tree: SpeciesDTO[], updated: SpeciesDTO): SpeciesDTO[] {
  return tree.map((top) =>
    top.id === updated.id
      ? updated
      : { ...top, subspecies: top.subspecies.map((sub) => (sub.id === updated.id ? updated : sub)) },
  );
}

export function useSpeciesData(campaignId: number): UseSpeciesDataResult {
  const [dmUserId, setDmUserId] = useState<number | null>(null);
  const [species, setSpecies] = useState<SpeciesDTO[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [skillDefinitions, setSkillDefinitions] = useState<SkillDefinitionDTO[]>([]);
  const [spells, setSpells] = useState<SpellSummaryDTO[]>([]);
  const [spellClasses, setSpellClasses] = useState<SelectionClassOption[]>([]);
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
        const result = await getSpeciesTree(campaignId, auth.id);
        if (cancelled) return;
        setSpecies(result);
      } catch (err) {
        if (cancelled) return;
        console.error("Failed to load species:", err);
        setError(getErrorMessage(err, "Failed to load species."));
      } finally {
        if (!cancelled) setLoading(false);
      }
    }

    // Same as useSubclassesData: reference data for the Effect editor.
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
  }, [campaignId]);

  const reload = useCallback(async () => {
    if (dmUserId === null) return;
    try {
      setSpecies(await getSpeciesTree(campaignId, dmUserId));
      setError(null);
    } catch (err) {
      console.error("Failed to load species:", err);
      setError(getErrorMessage(err, "Failed to load species."));
    }
  }, [campaignId, dmUserId]);

  // Create and delete reload: they change a parent's subspecies and leaf flag.
  const createSpeciesFn = useCallback(
    async (dto: SpeciesRequestDTO): Promise<SpeciesDTO> => {
      if (dmUserId === null) throw new Error("Failed to create species.");
      let created: SpeciesDTO;
      try {
        created = await createSpeciesRequest(campaignId, dmUserId, dto);
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to create species."));
      }
      await reload();
      return created;
    },
    [campaignId, dmUserId, reload],
  );

  const updateSpeciesFn = useCallback(
    async (speciesId: number, dto: SpeciesRequestDTO) => {
      if (dmUserId === null) return;
      try {
        const updated = await updateSpeciesRequest(campaignId, dmUserId, speciesId, dto);
        setSpecies((prev) => replaceInTree(prev, updated));
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to save species."));
      }
    },
    [campaignId, dmUserId],
  );

  const deleteSpeciesFn = useCallback(
    async (speciesId: number) => {
      if (dmUserId === null) return;
      try {
        await deleteSpeciesRequest(campaignId, dmUserId, speciesId);
      } catch (err) {
        throw new Error(getErrorMessage(err, "Failed to delete species."));
      }
      await reload();
    },
    [campaignId, dmUserId, reload],
  );

  const treeApiFor = useCallback(
    (speciesId: number): SpeciesTreeApi => {
      const root: FeatureTreeRoot = { kind: "species", id: speciesId };

      async function mutate(call: (dmId: number) => Promise<SpeciesDTO>, fallback: string): Promise<void> {
        if (dmUserId === null) return;
        try {
          const updated = await call(dmUserId);
          setSpecies((prev) => replaceInTree(prev, updated));
        } catch (err) {
          throw new Error(getErrorMessage(err, fallback));
        }
      }

      return {
        createFeature: (dto) =>
          mutate((dmId) => treeCreateFeature<SpeciesDTO>(campaignId, dmId, root, dto), "Failed to create feature."),
        updateFeature: (featureId, dto) =>
          mutate(
            (dmId) => treeUpdateFeature<SpeciesDTO>(campaignId, dmId, root, featureId, dto),
            "Failed to save feature.",
          ),
        deleteFeature: (featureId) =>
          mutate(
            (dmId) => treeDeleteFeature<SpeciesDTO>(campaignId, dmId, root, featureId),
            "Failed to delete feature.",
          ),
        createOption: (choiceId, dto) =>
          mutate(
            (dmId) => treeCreateOption<SpeciesDTO>(campaignId, dmId, root, choiceId, dto),
            "Failed to create option.",
          ),
        createAction: (featureId, dto) =>
          mutate(
            (dmId) => treeCreateAction<SpeciesDTO>(campaignId, dmId, root, featureId, dto),
            "Failed to create action.",
          ),
        updateAction: (featureId, actionId, dto) =>
          mutate(
            (dmId) => treeUpdateAction<SpeciesDTO>(campaignId, dmId, root, featureId, actionId, dto),
            "Failed to save action.",
          ),
        deleteAction: (featureId, actionId) =>
          mutate(
            (dmId) => treeDeleteAction<SpeciesDTO>(campaignId, dmId, root, featureId, actionId),
            "Failed to delete action.",
          ),
        createPassive: (featureId, dto) =>
          mutate(
            (dmId) => treeCreatePassive<SpeciesDTO>(campaignId, dmId, root, featureId, dto),
            "Failed to create passive.",
          ),
        updatePassive: (featureId, passiveId, dto) =>
          mutate(
            (dmId) => treeUpdatePassive<SpeciesDTO>(campaignId, dmId, root, featureId, passiveId, dto),
            "Failed to save passive.",
          ),
        deletePassive: (featureId, passiveId) =>
          mutate(
            (dmId) => treeDeletePassive<SpeciesDTO>(campaignId, dmId, root, featureId, passiveId),
            "Failed to delete passive.",
          ),
        createEffect: (featureId, passiveId, dto) =>
          mutate(
            (dmId) => treeCreateEffect<SpeciesDTO>(campaignId, dmId, root, featureId, passiveId, dto),
            "Failed to create effect.",
          ),
        updateEffect: (featureId, passiveId, effectType, effectId, dto) =>
          mutate(
            (dmId) =>
              treeUpdateEffect<SpeciesDTO>(campaignId, dmId, root, featureId, passiveId, effectType, effectId, dto),
            "Failed to save effect.",
          ),
        deleteEffect: (featureId, passiveId, effectType, effectId) =>
          mutate(
            (dmId) => treeDeleteEffect<SpeciesDTO>(campaignId, dmId, root, featureId, passiveId, effectType, effectId),
            "Failed to delete effect.",
          ),
      };
    },
    [campaignId, dmUserId],
  );

  return {
    species,
    loading,
    error,
    reload,
    createSpecies: createSpeciesFn,
    updateSpecies: updateSpeciesFn,
    deleteSpecies: deleteSpeciesFn,
    treeApiFor,
    skillDefinitions,
    spells,
    spellClasses,
    referenceError,
  };
}
