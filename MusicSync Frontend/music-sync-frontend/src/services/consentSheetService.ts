import axios from "axios";
import { api } from "@/services/authService";
import {
  ConsentItemDTO,
  ConsentItemRequestDTO,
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

// --- The DM's campaign blueprint (MUSYNC-245). All DM-only. ---

export async function getConsentItems(
  campaignId: number,
  dmId: number,
): Promise<ConsentItemDTO[]> {
  const response = await api.get<ConsentItemDTO[]>(
    `/${campaignId}/consent-items`,
    { params: { userId: dmId } },
  );
  return response.data;
}

export async function createConsentItem(
  campaignId: number,
  dmId: number,
  dto: ConsentItemRequestDTO,
): Promise<ConsentItemDTO> {
  const response = await api.post<ConsentItemDTO>(
    `/${campaignId}/consent-items`,
    dto,
    { params: { userId: dmId } },
  );
  return response.data;
}

export async function renameConsentItem(
  campaignId: number,
  dmId: number,
  itemId: number,
  dto: ConsentItemRequestDTO,
): Promise<ConsentItemDTO> {
  const response = await api.patch<ConsentItemDTO>(
    `/${campaignId}/consent-items/${itemId}`,
    dto,
    { params: { userId: dmId } },
  );
  return response.data;
}

export async function deleteConsentItem(
  campaignId: number,
  dmId: number,
  itemId: number,
): Promise<void> {
  await api.delete(`/${campaignId}/consent-items/${itemId}`, {
    params: { userId: dmId },
  });
}

// Same shape as notesService's helper: the backend sends {"message": "..."}
// on 400/403/404/409, and the DM needs to read the 409 text verbatim to know
// a name is already taken.
export function getErrorMessage(err: unknown, fallback: string): string {
  if (
    axios.isAxiosError(err) &&
    typeof err.response?.data?.message === "string"
  ) {
    return err.response.data.message;
  }
  return fallback;
}
