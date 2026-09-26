// Mirrors org.wolvitor.dtos.SongRequest.SongRequestDTO (returned by the
// song-request endpoints and pushed on
// /topic/campaign/{campaignId}/song-requests).
export interface SongRequestDTO {
  id: number;
  requestedByUserId: number;
  requestedByName: string;
  musicTrackId: number;
  title: string;
  // Nullable on the backend (seed data ships tracks without one), matching
  // MusicTrackDTO's convention.
  artist?: string;
  sourceType: "LOCAL" | "REMOTE";
  requestedAt: string;
}

export interface CreateSongRequestRequestDTO {
  musicTrackId: number;
}
