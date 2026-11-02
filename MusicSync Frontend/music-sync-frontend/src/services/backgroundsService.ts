import { api } from "@/services/authService";
import { BackgroundDTO, BackgroundRequestDTO, BackgroundSummaryDTO } from "@/types/BackgroundsTypes";

// Background CRUD. The parts go through featureTreeService with
// { kind: "background", id }.

export async function getBackgrounds(campaignId: number, dmId: number): Promise<BackgroundSummaryDTO[]> {
  const response = await api.get<BackgroundSummaryDTO[]>(`/${campaignId}/backgrounds`, { params: { userId: dmId } });
  return response.data;
}

export async function getBackground(campaignId: number, dmId: number, backgroundId: number): Promise<BackgroundDTO> {
  const response = await api.get<BackgroundDTO>(`/${campaignId}/backgrounds/${backgroundId}`, {
    params: { userId: dmId },
  });
  return response.data;
}

export async function createBackground(
  campaignId: number,
  dmId: number,
  dto: BackgroundRequestDTO,
): Promise<BackgroundDTO> {
  const response = await api.post<BackgroundDTO>(`/${campaignId}/backgrounds`, dto, { params: { userId: dmId } });
  return response.data;
}

// A full replace: gold and the whole equipment list are always sent.
export async function updateBackground(
  campaignId: number,
  dmId: number,
  backgroundId: number,
  dto: BackgroundRequestDTO,
): Promise<BackgroundDTO> {
  const response = await api.put<BackgroundDTO>(`/${campaignId}/backgrounds/${backgroundId}`, dto, {
    params: { userId: dmId },
  });
  return response.data;
}

export async function deleteBackground(campaignId: number, dmId: number, backgroundId: number): Promise<void> {
  await api.delete(`/${campaignId}/backgrounds/${backgroundId}`, { params: { userId: dmId } });
}
