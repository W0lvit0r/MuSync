import { api } from "@/services/authService";
import {
  InitiateTeamUpRequestDTO,
  TeamUpRollRequestDTO,
  TeamUpRollResponseDTO,
  TeamUpSessionDTO,
} from "@/types/TeamUpTypes";

export async function initiateTeamUp(
  campaignId: string,
  dmUserId: number,
  request: InitiateTeamUpRequestDTO,
): Promise<TeamUpSessionDTO> {
  const response = await api.post<TeamUpSessionDTO>(
    `/potioncraft/${campaignId}/teamup`,
    request,
    { params: { userId: dmUserId } },
  );
  return response.data;
}

export async function rollTeamUp(
  campaignId: string,
  sessionId: number,
  dmUserId: number,
  request: TeamUpRollRequestDTO,
): Promise<TeamUpRollResponseDTO> {
  const response = await api.post<TeamUpRollResponseDTO>(
    `/potioncraft/${campaignId}/teamup/${sessionId}/roll`,
    request,
    { params: { userId: dmUserId } },
  );
  return response.data;
}

export async function abortTeamUp(
  campaignId: string,
  sessionId: number,
  dmUserId: number,
): Promise<void> {
  await api.post(
    `/potioncraft/${campaignId}/teamup/${sessionId}/abort`,
    null,
    { params: { userId: dmUserId } },
  );
}
