import { BrewOutcome, CatalogItemDTO, DieType } from "@/types/PotionCraftTypes";

// Mirrors org.wolvitor.enums.TeamUpMode.
export type TeamUpMode = "LEARNING" | "BREWING";

// Mirrors org.wolvitor.dtos.PotionCraft.InitiateTeamUpRequestDTO (request
// body for POST .../teamup).
export interface InitiateTeamUpRequestDTO {
  recipeId: number;
  participantUserIds: number[];
}

// Mirrors org.wolvitor.dtos.PotionCraft.TeamUpParticipantDTO. `lastRoll` is
// this participant's own roll+bonus TOTAL from their most recent round (not
// the group's shared highest) — confirmed in TeamUpService.roll():
// `participant.setLastRoll(totalsByUser.get(...))`. null until they've
// rolled at least once.
export interface TeamUpParticipantDTO {
  userId: number;
  name: string;
  lastRoll: number | null;
}

// Mirrors org.wolvitor.dtos.PotionCraft.TeamUpSessionDTO (broadcast on
// /topic/campaign/{campaignId}/teamup on every initiate/roll/abort). Both
// progress fields are null in Learning mode.
export interface TeamUpSessionDTO {
  id: number;
  campaignId: number;
  recipeId: number;
  mode: TeamUpMode;
  investedHours: number | null;
  brewingProgress: number | null;
  participants: TeamUpParticipantDTO[];
  active: boolean;
}

// Mirrors org.wolvitor.dtos.PotionCraft.TeamUpParticipantRollDTO.
export interface TeamUpParticipantRollDTO {
  userId: number;
  die: DieType;
  bonus: number;
}

// Mirrors org.wolvitor.dtos.PotionCraft.TeamUpRollRequestDTO (request body
// for POST .../teamup/{sessionId}/roll).
export interface TeamUpRollRequestDTO {
  rolls: TeamUpParticipantRollDTO[];
}

// Mirrors org.wolvitor.dtos.PotionCraft.TeamUpParticipantRollResultDTO.
export interface TeamUpParticipantRollResultDTO {
  userId: number;
  roll: number;
  bonus: number;
  total: number;
}

// Mirrors org.wolvitor.dtos.PotionCraft.TeamUpRollResponseDTO. Only ever
// delivered directly to the DM (the caller of rollTeamUp) — never
// broadcast. See the design doc's "Outcome visibility" section.
export interface TeamUpRollResponseDTO {
  mode: TeamUpMode;
  results: TeamUpParticipantRollResultDTO[];
  highest: number;
  finishedUserIds: number[];
  investedHours: number | null;
  brewingProgress: number | null;
  outcome: BrewOutcome | null;
  resultItem: CatalogItemDTO | null;
}
