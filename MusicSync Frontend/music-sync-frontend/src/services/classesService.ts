import axios from "axios";
import { api } from "@/services/authService";
import {
  ActionRequestDTO,
  ClassDTO,
  CreateClassRequestDTO,
  FeatureRequestDTO,
  RenameClassRequestDTO,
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
  dto: RenameClassRequestDTO,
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

export function getErrorMessage(err: unknown, fallback: string): string {
  if (
    axios.isAxiosError(err) &&
    typeof err.response?.data?.message === "string"
  ) {
    return err.response.data.message;
  }
  return fallback;
}
