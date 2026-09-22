import axios from "axios";
import { api } from "@/services/authService";
import {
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
import {
  ActionRequestDTO,
  ClassDTO,
  ClassEntryDTO,
  ClassSpellBudgetRowDTO,
  CreateClassRequestDTO,
  EffectRequestDTO,
  EffectType,
  FeatureRequestDTO,
  OptionRequestDTO,
  PassiveRequestDTO,
  UpdateClassRequestDTO,
} from "@/types/ClassesTypes";

// Re-exported so existing imports of the strip helpers from this module
// keep working; the implementations now live in featureTreeService.ts to
// avoid a circular import (that module needs them, and this module needs
// its tree* functions).
export { stripAttackOnlyFields, stripIrrelevantEffectFields } from "@/services/featureTreeService";

export async function getClasses(
  campaignId: number,
  dmId: number,
): Promise<ClassDTO[]> {
  const response = await api.get<ClassDTO[]>(`/${campaignId}/classes`, {
    params: { userId: dmId },
  });
  return response.data;
}

export async function getClass(
  campaignId: number,
  dmId: number,
  classId: number,
): Promise<ClassDTO> {
  const response = await api.get<ClassDTO>(
    `/${campaignId}/classes/${classId}`,
    { params: { userId: dmId } },
  );
  return response.data;
}

export async function createClass(
  campaignId: number,
  dmId: number,
  dto: CreateClassRequestDTO,
): Promise<ClassDTO> {
  const response = await api.post<ClassDTO>(`/${campaignId}/classes`, dto, {
    params: { userId: dmId },
  });
  return response.data;
}

export async function renameClass(
  campaignId: number,
  dmId: number,
  classId: number,
  dto: UpdateClassRequestDTO,
): Promise<ClassDTO> {
  const response = await api.put<ClassDTO>(
    `/${campaignId}/classes/${classId}`,
    dto,
    { params: { userId: dmId } },
  );
  return response.data;
}

export async function deleteClass(
  campaignId: number,
  dmId: number,
  classId: number,
): Promise<void> {
  await api.delete(`/${campaignId}/classes/${classId}`, {
    params: { userId: dmId },
  });
}

// PUT /{campaignId}/classes/{classId}/budgets -- full-replace, not a merge.
// Only a homebrew class can be targeted.
export async function setClassBudgets(
  campaignId: number,
  dmId: number,
  classId: number,
  rows: ClassSpellBudgetRowDTO[],
): Promise<ClassDTO> {
  const response = await api.put<ClassDTO>(
    `/${campaignId}/classes/${classId}/budgets`,
    { rows },
    { params: { userId: dmId } },
  );
  return response.data;
}

// PUT /{campaignId}/classes/{classId}/replaces -- replacesClassId: null is
// a real state (clears the link), unlike UpdateClassRequestDTO's fields.
export async function setClassReplaces(
  campaignId: number,
  dmId: number,
  classId: number,
  replacesClassId: number | null,
): Promise<ClassDTO> {
  const response = await api.put<ClassDTO>(
    `/${campaignId}/classes/${classId}/replaces`,
    { replacesClassId },
    { params: { userId: dmId } },
  );
  return response.data;
}

// POST /{campaignId}/classes/{classId}/copy -- classId must be a global
// class. Deep-copies its feature tree and budgets into a new homebrew
// class. An omitted/blank name lets the backend auto-generate one.
export async function copyClass(
  campaignId: number,
  dmId: number,
  classId: number,
  name?: string,
): Promise<ClassDTO> {
  const response = await api.post<ClassDTO>(
    `/${campaignId}/classes/${classId}/copy`,
    { name: name ?? null },
    { params: { userId: dmId } },
  );
  return response.data;
}

// GET /{campaignId}/class-entries -- DM Space's class-entry assignment
// panel: one row per character class entry across the campaign.
export async function getClassEntries(
  campaignId: number,
  dmId: number,
): Promise<ClassEntryDTO[]> {
  const response = await api.get<ClassEntryDTO[]>(`/${campaignId}/class-entries`, {
    params: { userId: dmId },
  });
  return response.data;
}

// PUT /{campaignId}/class-entries/{entryId} -- (re)points a character's
// class entry at a class, global or this campaign's own homebrew.
export async function assignClassEntry(
  campaignId: number,
  dmId: number,
  entryId: number,
  classId: number,
): Promise<ClassEntryDTO> {
  const response = await api.put<ClassEntryDTO>(
    `/${campaignId}/class-entries/${entryId}`,
    { classId },
    { params: { userId: dmId } },
  );
  return response.data;
}

// PUT /{campaignId}/class-entries/{entryId}/subclass -- links (or, with
// null, clears the link of) a character's class entry to a subclass of its
// linked class.
export async function assignClassEntrySubclass(
  campaignId: number,
  dmId: number,
  entryId: number,
  subclassId: number | null,
): Promise<ClassEntryDTO> {
  const response = await api.put<ClassEntryDTO>(
    `/${campaignId}/class-entries/${entryId}/subclass`,
    { subclassId },
    { params: { userId: dmId } },
  );
  return response.data;
}

export async function createFeature(
  campaignId: number,
  dmId: number,
  classId: number,
  dto: FeatureRequestDTO,
): Promise<ClassDTO> {
  return treeCreateFeature<ClassDTO>(campaignId, dmId, { kind: "class", id: classId }, dto);
}

export async function updateFeature(
  campaignId: number,
  dmId: number,
  classId: number,
  featureId: number,
  dto: FeatureRequestDTO,
): Promise<ClassDTO> {
  return treeUpdateFeature<ClassDTO>(
    campaignId, dmId, { kind: "class", id: classId }, featureId, dto,
  );
}

export async function deleteFeature(
  campaignId: number,
  dmId: number,
  classId: number,
  featureId: number,
): Promise<ClassDTO> {
  return treeDeleteFeature<ClassDTO>(
    campaignId, dmId, { kind: "class", id: classId }, featureId,
  );
}

export async function createAction(
  campaignId: number,
  dmId: number,
  classId: number,
  featureId: number,
  dto: ActionRequestDTO,
): Promise<ClassDTO> {
  return treeCreateAction<ClassDTO>(campaignId, dmId, { kind: "class", id: classId }, featureId, dto);
}

export async function createOption(
  campaignId: number,
  dmId: number,
  classId: number,
  choiceId: number,
  dto: OptionRequestDTO,
): Promise<ClassDTO> {
  return treeCreateOption<ClassDTO>(campaignId, dmId, { kind: "class", id: classId }, choiceId, dto);
}

export async function updateAction(
  campaignId: number,
  dmId: number,
  classId: number,
  featureId: number,
  actionId: number,
  dto: ActionRequestDTO,
): Promise<ClassDTO> {
  return treeUpdateAction<ClassDTO>(
    campaignId, dmId, { kind: "class", id: classId }, featureId, actionId, dto,
  );
}

export async function deleteAction(
  campaignId: number,
  dmId: number,
  classId: number,
  featureId: number,
  actionId: number,
): Promise<ClassDTO> {
  return treeDeleteAction<ClassDTO>(
    campaignId, dmId, { kind: "class", id: classId }, featureId, actionId,
  );
}

export async function createPassive(
  campaignId: number,
  dmId: number,
  classId: number,
  featureId: number,
  dto: PassiveRequestDTO,
): Promise<ClassDTO> {
  return treeCreatePassive<ClassDTO>(campaignId, dmId, { kind: "class", id: classId }, featureId, dto);
}

export async function updatePassive(
  campaignId: number,
  dmId: number,
  classId: number,
  featureId: number,
  passiveId: number,
  dto: PassiveRequestDTO,
): Promise<ClassDTO> {
  return treeUpdatePassive<ClassDTO>(
    campaignId, dmId, { kind: "class", id: classId }, featureId, passiveId, dto,
  );
}

export async function deletePassive(
  campaignId: number,
  dmId: number,
  classId: number,
  featureId: number,
  passiveId: number,
): Promise<ClassDTO> {
  return treeDeletePassive<ClassDTO>(
    campaignId, dmId, { kind: "class", id: classId }, featureId, passiveId,
  );
}

export async function createEffect(
  campaignId: number,
  dmId: number,
  classId: number,
  featureId: number,
  passiveId: number,
  dto: EffectRequestDTO,
): Promise<ClassDTO> {
  return treeCreateEffect<ClassDTO>(
    campaignId, dmId, { kind: "class", id: classId }, featureId, passiveId, dto,
  );
}

export async function updateEffect(
  campaignId: number,
  dmId: number,
  classId: number,
  featureId: number,
  passiveId: number,
  effectType: EffectType,
  effectId: number,
  dto: EffectRequestDTO,
): Promise<ClassDTO> {
  return treeUpdateEffect<ClassDTO>(
    campaignId, dmId, { kind: "class", id: classId }, featureId, passiveId, effectType, effectId, dto,
  );
}

export async function deleteEffect(
  campaignId: number,
  dmId: number,
  classId: number,
  featureId: number,
  passiveId: number,
  effectType: EffectType,
  effectId: number,
): Promise<ClassDTO> {
  return treeDeleteEffect<ClassDTO>(
    campaignId, dmId, { kind: "class", id: classId }, featureId, passiveId, effectType, effectId,
  );
}

export function getErrorMessage(err: unknown, fallback: string): string {
  if (
    axios.isAxiosError(err) &&
    typeof err.response?.data?.message === "string"
  ) {
    return err.response.data.message;
  }
  return fallback;
}
