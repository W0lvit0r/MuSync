import { api } from "@/services/authService";
import {
  ConsentSheetEntryDTO,
  ConsentTopicSummaryDTO,
  UpsertConsentSheetRequestDTO,
} from "@/types/ConsentSheetTypes";

export async function getConsentSheet(
  campaignId: number,
  playerId: number,
): Promise<ConsentSheetEntryDTO[]> {
  const response = await api.get<ConsentSheetEntryDTO[]>(
    `/${campaignId}/consent-sheet`,
    { params: { userId: playerId } },
  );
  return response.data;
}

export async function saveConsentSheet(
  campaignId: number,
  playerId: number,
  dto: UpsertConsentSheetRequestDTO,
): Promise<ConsentSheetEntryDTO[]> {
  const response = await api.post<ConsentSheetEntryDTO[]>(
    `/${campaignId}/consent-sheet`,
    dto,
    { params: { userId: playerId } },
  );
  return response.data;
}

export async function getConsentSummary(
  campaignId: number,
  dmId: number,
): Promise<ConsentTopicSummaryDTO[]> {
  const response = await api.get<ConsentTopicSummaryDTO[]>(
    `/${campaignId}/consent-summary`,
    { params: { userId: dmId } },
  );
  return response.data;
}
