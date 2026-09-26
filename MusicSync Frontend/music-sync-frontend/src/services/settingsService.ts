import { api } from "./authService";
import { SettingsDTO } from "@/types/SettingsTypes";
import { gatherAllLocalFiles } from "./musicService";

export async function getSettings(campaignId: number): Promise<SettingsDTO> {
  const response = await api.get<SettingsDTO>(
    `campaigns/${campaignId}/settings`,
  );
  return response.data;
}

export async function editSettings(
  campaignId: number,
  dto: SettingsDTO,
): Promise<SettingsDTO> {
  const response = await api.put<SettingsDTO>(
    `campaigns/${campaignId}/settings`,
    dto,
  );
  return response.data;
}

export async function sync(campaignId: number) {
  await api.get(`/campaigns/${campaignId}/sync`);
}

export async function syncLocal(campaignId: number) {
  const dto = await gatherAllLocalFiles();
  await api.post(`/campaigns/${campaignId}/sync`, dto);
}
