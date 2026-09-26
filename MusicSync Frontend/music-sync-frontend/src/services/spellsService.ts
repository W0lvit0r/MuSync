import { api } from "@/services/authService";
import {
  PageDTO,
  SPELL_PAGE_SIZE,
  SpellDTO,
  SpellListDTO,
  SpellRequestDTO,
  SpellSearchFilters,
} from "@/types/SpellsTypes";
import { SpellSummaryDTO } from "@/types/ClassesTypes";

// GET /{campaignId}/spells returns global spells plus this campaign's
// homebrew, paged and sorted by level then name. Any campaign member may
// search; everything else here is DM-only.
export async function searchSpells(
  campaignId: number,
  userId: number,
  filters: SpellSearchFilters,
  page: number,
  size: number = SPELL_PAGE_SIZE,
): Promise<PageDTO<SpellDTO>> {
  const params: Record<string, string | number> = { userId, page, size };
  const name = filters.name.trim();
  if (name) params.name = name;
  if (filters.level !== null) params.level = filters.level;
  if (filters.school !== null) params.school = filters.school;
  const response = await api.get<PageDTO<SpellDTO>>(`/${campaignId}/spells`, { params });
  if (!Array.isArray(response.data?.content)) {
    throw new Error("Unexpected response from the spell search.");
  }
  return response.data;
}

// GET /{campaignId}/spells/summary returns every global spell plus this
// campaign's homebrew, unpaged, as slim rows -- for pickers and id->name
// lookups. Any campaign member may call it.
export async function getSpells(
  campaignId: number,
  userId: number,
): Promise<SpellSummaryDTO[]> {
  const response = await api.get<SpellSummaryDTO[]>(`/${campaignId}/spells/summary`, {
    params: { userId },
  });
  return response.data;
}

export async function createSpell(
  campaignId: number,
  userId: number,
  dto: SpellRequestDTO,
): Promise<SpellDTO> {
  const response = await api.post<SpellDTO>(`/${campaignId}/spells`, dto, {
    params: { userId },
  });
  return response.data;
}

export async function updateSpell(
  campaignId: number,
  userId: number,
  spellId: number,
  dto: SpellRequestDTO,
): Promise<SpellDTO> {
  const response = await api.put<SpellDTO>(`/${campaignId}/spells/${spellId}`, dto, {
    params: { userId },
  });
  return response.data;
}

export async function getSpellLists(
  campaignId: number,
  userId: number,
): Promise<SpellListDTO[]> {
  const response = await api.get<SpellListDTO[]>(`/${campaignId}/spelllists`, {
    params: { userId },
  });
  return response.data;
}

export async function createSpellList(
  campaignId: number,
  userId: number,
  name: string,
): Promise<SpellListDTO> {
  const response = await api.post<SpellListDTO>(
    `/${campaignId}/spelllists`,
    { name },
    { params: { userId } },
  );
  return response.data;
}

export async function renameSpellList(
  campaignId: number,
  userId: number,
  listId: number,
  name: string,
): Promise<SpellListDTO> {
  const response = await api.put<SpellListDTO>(
    `/${campaignId}/spelllists/${listId}`,
    { name },
    { params: { userId } },
  );
  return response.data;
}

export async function deleteSpellList(
  campaignId: number,
  userId: number,
  listId: number,
): Promise<void> {
  await api.delete(`/${campaignId}/spelllists/${listId}`, { params: { userId } });
}

// Both PUTs replace the whole set -- callers must send every id they want
// to keep. class-model-merge (D10): one flat classIds list, global or
// homebrew -- the old two-key body is rejected by the backend with a
// "This app version is out of date" 400, so never resurrect it.
export async function setSpellListClasses(
  campaignId: number,
  userId: number,
  listId: number,
  classIds: number[],
): Promise<SpellListDTO> {
  const response = await api.put<SpellListDTO>(
    `/${campaignId}/spelllists/${listId}/classes`,
    { classIds },
    { params: { userId } },
  );
  return response.data;
}

export async function setSpellListSpells(
  campaignId: number,
  userId: number,
  listId: number,
  spellIds: number[],
): Promise<SpellListDTO> {
  const response = await api.put<SpellListDTO>(
    `/${campaignId}/spelllists/${listId}/spells`,
    { spellIds },
    { params: { userId } },
  );
  return response.data;
}
