import { api } from "@/services/authService";
import { SpellSummaryDTO } from "@/types/ClassesTypes";

// GET /{campaignId}/spells/summary returns every global spell plus this
// campaign's homebrew, unpaged, as slim rows; the caller only needs to be a
// campaign member. (GET /{campaignId}/spells is the paged search and returns
// a page object, not a list.)
export async function getSpells(
  campaignId: number,
  userId: number,
): Promise<SpellSummaryDTO[]> {
  const response = await api.get<SpellSummaryDTO[]>(`/${campaignId}/spells/summary`, {
    params: { userId },
  });
  return response.data;
}
