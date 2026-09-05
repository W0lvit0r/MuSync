import { api } from "@/services/authService";
import {
  CreateSongRequestRequestDTO,
  SongRequestDTO,
} from "@/types/SongRequestTypes";

export async function createSongRequest(
  campaignId: number,
  userId: number,
  musicTrackId: number,
): Promise<SongRequestDTO> {
  const dto: CreateSongRequestRequestDTO = { musicTrackId };
  const response = await api.post<SongRequestDTO>(
    `/${campaignId}/song-requests`,
    dto,
    { params: { userId } },
  );
  return response.data;
}

export async function getSongRequests(
  campaignId: number,
  dmUserId: number,
): Promise<SongRequestDTO[]> {
  const response = await api.get<SongRequestDTO[]>(
    `/${campaignId}/song-requests`,
    { params: { userId: dmUserId } },
  );
  return response.data;
}

export async function declineSongRequest(
  campaignId: number,
  requestId: number,
  dmUserId: number,
): Promise<void> {
  await api.delete(`/${campaignId}/song-requests/${requestId}`, {
    params: { userId: dmUserId },
  });
}

export async function playSongRequest(
  campaignId: number,
  requestId: number,
  dmUserId: number,
): Promise<void> {
  await api.post(`/${campaignId}/song-requests/${requestId}/play`, null, {
    params: { userId: dmUserId },
  });
}
