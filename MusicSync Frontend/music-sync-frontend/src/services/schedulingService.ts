import { api } from "@/services/authService";
import {
  PossibleDateDTO,
  SchedulingSheetDTO,
  UpsertSchedulingSheetRequestDTO,
} from "@/types/SchedulingTypes";

export async function getSchedulingSheet(
  campaignId: number,
  playerId: number,
): Promise<SchedulingSheetDTO> {
  const response = await api.get<SchedulingSheetDTO>(
    `/${campaignId}/scheduling-sheet`,
    { params: { userId: playerId } },
  );
  return response.data;
}

export async function saveSchedulingSheet(
  campaignId: number,
  playerId: number,
  dto: UpsertSchedulingSheetRequestDTO,
): Promise<SchedulingSheetDTO> {
  const response = await api.post<SchedulingSheetDTO>(
    `/${campaignId}/scheduling-sheet`,
    dto,
    { params: { userId: playerId } },
  );
  return response.data;
}

export async function getSchedulingStrikeouts(
  campaignId: number,
  callerId: number,
): Promise<string[]> {
  const response = await api.get<string[]>(
    `/${campaignId}/scheduling-strikeouts`,
    { params: { userId: callerId } },
  );
  return response.data;
}

export async function toggleSchedulingStrikeout(
  campaignId: number,
  dmId: number,
  date: string,
): Promise<string[]> {
  const response = await api.post<string[]>(
    `/${campaignId}/scheduling-strikeouts`,
    { date },
    { params: { userId: dmId } },
  );
  return response.data;
}

export async function getPossibleSchedulingDates(
  campaignId: number,
  dmId: number,
  playerIds?: number[],
): Promise<PossibleDateDTO[]> {
  const params: Record<string, unknown> = { userId: dmId };
  if (playerIds && playerIds.length > 0) {
    params.playerIds = playerIds.join(",");
  }
  const response = await api.get<PossibleDateDTO[]>(
    `/${campaignId}/scheduling-possible-dates`,
    { params },
  );
  return response.data;
}
