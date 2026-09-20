import axios from "axios";
import { api } from "@/services/authService";
import {
  ActionRequestDTO,
  ClassDTO,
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
