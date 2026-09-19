import axios from "axios";
import { api } from "@/services/authService";
import { CharacterDTO, ProficiencyLabelsDTO } from "@/types/CharacterSheetTypes";
import { SkillDefinitionDTO } from "@/types/ClassesTypes";

export async function getCharacters(
  campaignId: number,
  userId: number,
): Promise<CharacterDTO[]> {
  const response = await api.get<CharacterDTO[]>(
    `/${campaignId}/characters`,
    { params: { userId } },
  );
  return response.data;
}

export async function importCharacter(
  campaignId: number,
  userId: number,
  file: File,
): Promise<CharacterDTO> {
  const formData = new FormData();
  formData.append("file", file);
  // The shared `api` instance defaults to Content-Type: application/json
  // (authService.ts), which silently overrides FormData's own multipart
  // detection unless explicitly cleared here — same override
  // uploadNotePageImage (notesService.ts) already established.
  const response = await api.post<CharacterDTO>(
    `/${campaignId}/characters`,
    formData,
    { params: { userId }, headers: { "Content-Type": undefined } },
  );
  return response.data;
}

export function getErrorMessage(err: unknown, fallback: string): string {
  if (
    axios.isAxiosError(err) &&
    typeof err.response?.data?.message === "string"
  ) {
    return err.response.data.message;
  }
  return fallback;
}

// Global reference data (character-sheet-api.md §3) -- no campaignId/userId.
export async function getSkillDefinitions(): Promise<SkillDefinitionDTO[]> {
  const response = await api.get<SkillDefinitionDTO[]>("/skill-definitions");
  return response.data;
}

// Also global reference data (MUSYNC-250). A character's proficiencies come
// back as bare enum constants on CharacterDTO; these are the readable names
// to render them with.
export async function getProficiencyLabels(): Promise<ProficiencyLabelsDTO> {
  const response = await api.get<ProficiencyLabelsDTO>("/proficiencies/labels");
  return response.data;
}
