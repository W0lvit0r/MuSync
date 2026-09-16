import { api } from "@/services/authService";
import { SpellSummaryDTO } from "@/types/ClassesTypes";

// GET /{campaignId}/spells returns global spells plus this campaign's
// homebrew; the caller only needs to be a campaign member.
export async function getSpells(
  campaignId: number,
  userId: number,
  name?: string,
): Promise<SpellSummaryDTO[]> {
  const response = await api.get<SpellSummaryDTO[]>(`/${campaignId}/spells`, {
    params: name ? { userId, name } : { userId },
  });
  return response.data;
}
