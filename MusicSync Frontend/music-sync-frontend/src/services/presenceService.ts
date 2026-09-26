import { api } from "@/services/authService";
import { OnlinePlayerDTO } from "@/types/PresenceTypes";

export async function getOnlinePlayers(
  campaignId: number,
  userId: number,
): Promise<OnlinePlayerDTO[]> {
  const response = await api.get<OnlinePlayerDTO[]>(
    `/${campaignId}/players/online`,
    { params: { userId } },
  );
  return response.data;
}
