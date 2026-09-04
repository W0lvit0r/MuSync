import { api } from "./authService";
import { CampaignDTO, JoinCampaignDTO } from "@/types/CampaignTypes";

export async function getCampaigns(
  userId: number | undefined,
): Promise<CampaignDTO[]> {
  if (userId == null) {
    return [];
  }
  const response = await api.get("/campaigns/byUser/" + userId);
  return response.data;
}

export async function createCampaign(
  campaign: CampaignDTO,
): Promise<CampaignDTO> {
  const response = await api.post("/campaigns/create", campaign);
  return response.data;
}

export async function joinCampaign(joinDTO: JoinCampaignDTO): Promise<void> {
  const response = await api.put("/campaigns/join", joinDTO);
  return response.data;
}

export async function getCampaignById(
  campaignId: number,
): Promise<CampaignDTO> {
  const response = await api.get<CampaignDTO>(`/campaigns/${campaignId}`);
  return response.data;
}
