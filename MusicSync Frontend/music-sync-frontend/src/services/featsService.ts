import { api } from "@/services/authService";
import { FeatDTO, FeatRequestDTO, FeatSummaryDTO } from "@/types/FeatsTypes";

// Feat CRUD. The feature tree goes through featureTreeService with
// { kind: "feat", id } (P6).

export async function getFeats(campaignId: number, dmId: number): Promise<FeatSummaryDTO[]> {
  const response = await api.get<FeatSummaryDTO[]>(`/${campaignId}/feats`, { params: { userId: dmId } });
  return response.data;
}

export async function getFeat(campaignId: number, dmId: number, featId: number): Promise<FeatDTO> {
  const response = await api.get<FeatDTO>(`/${campaignId}/feats/${featId}`, { params: { userId: dmId } });
  return response.data;
}

export async function createFeat(campaignId: number, dmId: number, dto: FeatRequestDTO): Promise<FeatDTO> {
  const response = await api.post<FeatDTO>(`/${campaignId}/feats`, dto, { params: { userId: dmId } });
  return response.data;
}

// A full replace: the prerequisite list is always sent (D22).
export async function updateFeat(
  campaignId: number,
  dmId: number,
  featId: number,
  dto: FeatRequestDTO,
): Promise<FeatDTO> {
  const response = await api.put<FeatDTO>(`/${campaignId}/feats/${featId}`, dto, {
    params: { userId: dmId },
  });
  return response.data;
}

// 409 with a message when a character has the feat or another feat requires it (D20).
export async function deleteFeat(campaignId: number, dmId: number, featId: number): Promise<void> {
  await api.delete(`/${campaignId}/feats/${featId}`, { params: { userId: dmId } });
}
