import axios from "axios";
import { api } from "@/services/authService";
import {
  ActionRequestDTO,
  ClassDTO,
  ClassEntryDTO,
  ClassSpellBudgetRowDTO,
  CreateClassRequestDTO,
  EffectRequestDTO,
  EffectType,
  FeatureRequestDTO,
  PassiveRequestDTO,
  UpdateClassRequestDTO,
} from "@/types/ClassesTypes";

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

export async function createFeature(
  campaignId: number,
  dmId: number,
  classId: number,
  dto: FeatureRequestDTO,
): Promise<ClassDTO> {
  const response = await api.post<ClassDTO>(
    `/${campaignId}/classes/${classId}/features`,
    dto,
    { params: { userId: dmId } },
  );
  return response.data;
}

export async function updateFeature(
  campaignId: number,
  dmId: number,
  classId: number,
  featureId: number,
  dto: FeatureRequestDTO,
): Promise<ClassDTO> {
  const response = await api.put<ClassDTO>(
    `/${campaignId}/classes/${classId}/features/${featureId}`,
    dto,
    { params: { userId: dmId } },
  );
  return response.data;
}

export async function deleteFeature(
  campaignId: number,
  dmId: number,
  classId: number,
  featureId: number,
): Promise<ClassDTO> {
  const response = await api.delete<ClassDTO>(
    `/${campaignId}/classes/${classId}/features/${featureId}`,
    { params: { userId: dmId } },
  );
  return response.data;
}

// Defense-in-depth: the attack-only fields must never be sent when
// isAttack is false, matching the design spec's contract. ActionFormModal
// already builds its request body conditionally, but the service strips
// them again here so any other future caller gets the same guarantee.
export function stripAttackOnlyFields(dto: ActionRequestDTO): ActionRequestDTO {
  if (dto.isAttack) return dto;
  const {
    mainAbility,
    range,
    durationAmount,
    durationUnit,
    damages,
    attackModifier,
    ...rest
  } = dto;
  return rest;
}

export async function createAction(
  campaignId: number,
  dmId: number,
  classId: number,
  featureId: number,
  dto: ActionRequestDTO,
): Promise<ClassDTO> {
  const response = await api.post<ClassDTO>(
    `/${campaignId}/classes/${classId}/features/${featureId}/actions`,
    stripAttackOnlyFields(dto),
    { params: { userId: dmId } },
  );
  return response.data;
}

export async function updateAction(
  campaignId: number,
  dmId: number,
  classId: number,
  featureId: number,
  actionId: number,
  dto: ActionRequestDTO,
): Promise<ClassDTO> {
  const response = await api.put<ClassDTO>(
    `/${campaignId}/classes/${classId}/features/${featureId}/actions/${actionId}`,
    stripAttackOnlyFields(dto),
    { params: { userId: dmId } },
  );
  return response.data;
}

export async function deleteAction(
  campaignId: number,
  dmId: number,
  classId: number,
  featureId: number,
  actionId: number,
): Promise<ClassDTO> {
  const response = await api.delete<ClassDTO>(
    `/${campaignId}/classes/${classId}/features/${featureId}/actions/${actionId}`,
    { params: { userId: dmId } },
  );
  return response.data;
}

export async function createPassive(
  campaignId: number,
  dmId: number,
  classId: number,
  featureId: number,
  dto: PassiveRequestDTO,
): Promise<ClassDTO> {
  const response = await api.post<ClassDTO>(
    `/${campaignId}/classes/${classId}/features/${featureId}/passives`,
    dto,
    { params: { userId: dmId } },
  );
  return response.data;
}

export async function updatePassive(
  campaignId: number,
  dmId: number,
  classId: number,
  featureId: number,
  passiveId: number,
  dto: PassiveRequestDTO,
): Promise<ClassDTO> {
  const response = await api.put<ClassDTO>(
    `/${campaignId}/classes/${classId}/features/${featureId}/passives/${passiveId}`,
    dto,
    { params: { userId: dmId } },
  );
  return response.data;
}

export async function deletePassive(
  campaignId: number,
  dmId: number,
  classId: number,
  featureId: number,
  passiveId: number,
): Promise<ClassDTO> {
  const response = await api.delete<ClassDTO>(
    `/${campaignId}/classes/${classId}/features/${featureId}/passives/${passiveId}`,
    { params: { userId: dmId } },
  );
  return response.data;
}

// Same defense-in-depth as stripAttackOnlyFields: the contract rejects any
// Effect body carrying a field that doesn't belong to its targetType /
// valueSource / accessType, so only the matching ones are ever sent.
export function stripIrrelevantEffectFields(dto: EffectRequestDTO): EffectRequestDTO {
  switch (dto.effectType) {
    case "MODIFICATION": {
      const slot = {
        ADJUSTABLE_VALUE: { adjustableValue: dto.adjustableValue },
        SKILL: { skillDefinitionId: dto.skillDefinitionId },
        SAVING_THROW: { savingThrowAbility: dto.savingThrowAbility },
        SPEED: { speedType: dto.speedType },
        SENSE: { senseType: dto.senseType },
      }[dto.targetType];
      const value =
        dto.valueSource === "FLAT"
          ? { flatValue: dto.flatValue }
          : dto.valueSource === "ABILITY_MODIFIER"
            ? { sourceAbility: dto.sourceAbility }
            : {};
      return {
        effectType: "MODIFICATION",
        targetType: dto.targetType,
        ...slot,
        type: dto.type,
        valueSource: dto.valueSource,
        ...value,
        label: dto.label,
      };
    }
    case "CONDITION":
      return { effectType: "CONDITION", condition: dto.condition, mode: dto.mode };
    case "SPELL":
      return dto.accessType === "LIMITED"
        ? {
            effectType: "SPELL",
            spellId: dto.spellId,
            accessType: "LIMITED",
            maxUses: dto.maxUses,
            regainAt: dto.regainAt,
          }
        : { effectType: "SPELL", spellId: dto.spellId, accessType: "PERMANENT" };
  }
}

export async function createEffect(
  campaignId: number,
  dmId: number,
  classId: number,
  featureId: number,
  passiveId: number,
  dto: EffectRequestDTO,
): Promise<ClassDTO> {
  const response = await api.post<ClassDTO>(
    `/${campaignId}/classes/${classId}/features/${featureId}/passives/${passiveId}/effects`,
    stripIrrelevantEffectFields(dto),
    { params: { userId: dmId } },
  );
  return response.data;
}

// {effectType} is part of the PUT/DELETE path because each Effect subtype
// has its own table and id sequence -- an effectId alone is ambiguous.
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
  const response = await api.put<ClassDTO>(
    `/${campaignId}/classes/${classId}/features/${featureId}/passives/${passiveId}/effects/${effectType}/${effectId}`,
    stripIrrelevantEffectFields(dto),
    { params: { userId: dmId } },
  );
  return response.data;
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
  const response = await api.delete<ClassDTO>(
    `/${campaignId}/classes/${classId}/features/${featureId}/passives/${passiveId}/effects/${effectType}/${effectId}`,
    { params: { userId: dmId } },
  );
  return response.data;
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
