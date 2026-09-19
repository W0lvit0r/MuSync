import axios from "axios";
import { api } from "@/services/authService";
import {
  CharacterDTO,
  ProficiencyLabelsDTO,
  CharacterConditionDTO,
  ConditionDefinitionDTO,
  Conditions,
} from "@/types/CharacterSheetTypes";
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

// MUSYNC-257. The character-scoped conditions projection: every condition
// with whether it's applied, why, and whether the character is immune. The
// classes API stays DM-only -- this per-character view is the only thing the
// frontend reads of the class tree.
export async function getCharacterConditions(
  campaignId: number,
  characterId: number,
  userId: number,
): Promise<CharacterConditionDTO[]> {
  const response = await api.get<CharacterConditionDTO[]>(
    `/${campaignId}/characters/${characterId}/conditions`,
    { params: { userId } },
  );
  return response.data;
}

// Both writes are idempotent and both answer with the FULL projection, not
// just the changed row -- which is what lets the modal re-render from one
// authoritative response instead of patching local state.
export async function applyCondition(
  campaignId: number,
  characterId: number,
  userId: number,
  condition: Conditions,
): Promise<CharacterConditionDTO[]> {
  // The `null` body is load-bearing: axios's put(url, data, config) would
  // otherwise take this config object AS the body and send no params.
  const response = await api.put<CharacterConditionDTO[]>(
    `/${campaignId}/characters/${characterId}/conditions/${condition}`,
    null,
    { params: { userId } },
  );
  return response.data;
}

export async function unapplyCondition(
  campaignId: number,
  characterId: number,
  userId: number,
  condition: Conditions,
): Promise<CharacterConditionDTO[]> {
  const response = await api.delete<CharacterConditionDTO[]>(
    `/${campaignId}/characters/${characterId}/conditions/${condition}`,
    { params: { userId } },
  );
  return response.data;
}

// Global reference data -- no campaignId/userId, same shape as
// getSkillDefinitions and getProficiencyLabels.
export async function getConditionDefinitions(): Promise<ConditionDefinitionDTO[]> {
  const response = await api.get<ConditionDefinitionDTO[]>("/conditions");
  return response.data;
}
