import { api } from "@/services/authService";
import { SpeciesDTO, SpeciesEntryDTO, SpeciesRequestDTO } from "@/types/SpeciesTypes";

// Species CRUD and the character assignment. The feature tree goes through
// featureTreeService with { kind: "species", id } (F2).

export async function getSpeciesTree(campaignId: number, dmId: number): Promise<SpeciesDTO[]> {
  const response = await api.get<SpeciesDTO[]>(`/${campaignId}/species`, { params: { userId: dmId } });
  return response.data;
}

export async function createSpecies(
  campaignId: number,
  dmId: number,
  dto: SpeciesRequestDTO,
): Promise<SpeciesDTO> {
  const response = await api.post<SpeciesDTO>(`/${campaignId}/species`, dto, { params: { userId: dmId } });
  return response.data;
}

export async function updateSpecies(
  campaignId: number,
  dmId: number,
  speciesId: number,
  dto: SpeciesRequestDTO,
): Promise<SpeciesDTO> {
  const response = await api.put<SpeciesDTO>(`/${campaignId}/species/${speciesId}`, dto, {
    params: { userId: dmId },
  });
  return response.data;
}

// 409 with a message when a character is linked or subspecies remain.
export async function deleteSpecies(campaignId: number, dmId: number, speciesId: number): Promise<void> {
  await api.delete(`/${campaignId}/species/${speciesId}`, { params: { userId: dmId } });
}

export async function getSpeciesEntries(campaignId: number, dmId: number): Promise<SpeciesEntryDTO[]> {
  const response = await api.get<SpeciesEntryDTO[]>(`/${campaignId}/species-entries`, {
    params: { userId: dmId },
  });
  return response.data;
}

export async function assignSpecies(
  campaignId: number,
  dmId: number,
  characterId: number,
  speciesId: number | null,
): Promise<SpeciesEntryDTO> {
  const response = await api.put<SpeciesEntryDTO>(
    `/${campaignId}/species-entries/${characterId}`,
    { speciesId },
    { params: { userId: dmId } },
  );
  return response.data;
}
