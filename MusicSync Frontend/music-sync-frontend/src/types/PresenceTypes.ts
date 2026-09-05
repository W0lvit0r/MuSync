// Mirrors org.wolvitor.dtos.Presence.OnlinePlayerDTO (returned by
// GET /api/{campaignId}/players/online and pushed on
// /topic/campaign/{campaignId}/players).
export interface OnlinePlayerDTO {
  userId: number;
  name: string;
  dungeonMaster: boolean;
}
