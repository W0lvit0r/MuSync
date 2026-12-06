import axios from "axios";
import { api } from "@/services/authService";
import {
  CharacterDTO,
  ProficiencyLabelsDTO,
  CharacterConditionDTO,
  ConditionDefinitionDTO,
  Conditions,
  Spellbook,
} from "@/types/CharacterSheetTypes";
import {
  AdjustmentKind,
  CatalogSpell,
  CharacterCatalog,
  CharacterDraftRequest,
  CharacterEditorData,
  DraftFieldError,
} from "@/types/CharacterEditorTypes";
import { RestType, SkillDefinitionDTO } from "@/types/ClassesTypes";
import type { SpellDTO } from "@/types/SpellsTypes";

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

// spells-e3/e4. Everything the character sheet's Spells tab needs to render,
// in one read: slots, per-class budgets, and every entry (see
// CharacterSheetTypes.ts's Spellbook family for field docs).
export async function getSpellbook(
  campaignId: number,
  characterId: number,
  userId: number,
): Promise<Spellbook> {
  const response = await api.get<Spellbook>(
    `/${campaignId}/characters/${characterId}/spellbook`,
    { params: { userId } },
  );
  return response.data;
}

// Prepares (or, for a Known-caster class, learns) a spell through `classId`.
// `classId` is a real class the character casts through -- under Amendment
// A4, preparing through no class or an unrecognised one is disabled in the
// UI, and the backend rejects it too.
export async function prepareSpell(
  campaignId: number,
  characterId: number,
  spellId: number,
  userId: number,
  classId: number,
): Promise<void> {
  await api.put(
    `/${campaignId}/characters/${characterId}/spells/${spellId}`,
    { classId },
    { params: { userId } },
  );
}

// Unprepares a spell -- PATCH, never DELETE, which would discard the
// `known` flag and is a different operation entirely. `classId` is sent even
// when it's null: to the backend, an explicit `"classId": null` means "the
// class-less row", while an absent key means "unspecified", which 400s when
// the spell is held through two classes (Amendment A2).
export async function unprepareSpell(
  campaignId: number,
  characterId: number,
  spellId: number,
  userId: number,
  classId: number | null,
): Promise<void> {
  await api.patch(
    `/${campaignId}/characters/${characterId}/spells/${spellId}`,
    { prepared: false, classId },
    { params: { userId } },
  );
}

// --- E2 sheet-parity Task 8: use counters that spend ------------------------

// Exactly one of featureId/spellEffectId/characterPickId/characterFeatPickId
// is set per call -- the backend rejects none-or-several. `used` is the
// ABSOLUTE new spent count, not a delta (the caller -- useUseState --
// computes it from its own running total before sending).
export interface UseStateRequestDTO {
  featureId?: number;
  spellEffectId?: number;
  characterPickId?: number;
  characterFeatPickId?: number;
  characterFeatId?: number | null;
  used: number;
}

export interface UseStateResponseDTO {
  used: number;
}

export async function putUseState(
  campaignId: number,
  characterId: number,
  userId: number,
  body: UseStateRequestDTO,
): Promise<UseStateResponseDTO> {
  const response = await api.put<UseStateResponseDTO>(
    `/${campaignId}/characters/${characterId}/use-state`,
    body,
    { params: { userId } },
  );
  return response.data;
}

export interface RestResponseDTO {
  cleared: number;
}

export async function postRest(
  campaignId: number,
  characterId: number,
  userId: number,
  restType: RestType,
): Promise<RestResponseDTO> {
  const response = await api.post<RestResponseDTO>(
    `/${campaignId}/characters/${characterId}/rest`,
    { restType },
    { params: { userId } },
  );
  return response.data;
}

// Character creation / editing (character-sheet-api.md section 5).
export async function getCharacterCatalog(
  campaignId: number,
  userId: number,
): Promise<CharacterCatalog> {
  const response = await api.get<CharacterCatalog>(
    `/${campaignId}/character-catalog`,
    { params: { userId } },
  );
  return response.data;
}

// Character creation B3a: the member spell list -- every spell the campaign
// can see, with the classes whose list holds it there.
export async function getCatalogSpells(
  campaignId: number,
  userId: number,
): Promise<CatalogSpell[]> {
  const response = await api.get<CatalogSpell[]>(
    `/${campaignId}/character-catalog/spells`,
    { params: { userId } },
  );
  return response.data;
}

// Character creation B3b: one spell in full, for any campaign member; 404 for
// a spell the campaign cannot see.
export async function getCatalogSpell(
  campaignId: number,
  userId: number,
  spellId: number,
): Promise<SpellDTO> {
  const response = await api.get<SpellDTO>(
    `/${campaignId}/character-catalog/spells/${spellId}`,
    { params: { userId } },
  );
  return response.data;
}

export async function createCharacter(
  campaignId: number,
  userId: number,
  draft: CharacterDraftRequest,
): Promise<CharacterDTO> {
  const response = await api.post<CharacterDTO>(
    `/${campaignId}/characters/native`,
    draft,
    { params: { userId } },
  );
  return response.data;
}

export async function getCharacterForEdit(
  campaignId: number,
  characterId: number,
  userId: number,
): Promise<CharacterEditorData> {
  const response = await api.get<CharacterEditorData>(
    `/${campaignId}/characters/${characterId}/editor`,
    { params: { userId } },
  );
  return response.data;
}

export async function updateCharacter(
  campaignId: number,
  characterId: number,
  userId: number,
  draft: CharacterDraftRequest,
): Promise<CharacterDTO> {
  const response = await api.put<CharacterDTO>(
    `/${campaignId}/characters/${characterId}`,
    draft,
    { params: { userId } },
  );
  return response.data;
}

export async function deleteImportAdjustment(
  campaignId: number,
  characterId: number,
  userId: number,
  kind: AdjustmentKind,
  id: number,
): Promise<CharacterEditorData> {
  const response = await api.delete<CharacterEditorData>(
    `/${campaignId}/characters/${characterId}/adjustments/${kind}/${id}`,
    { params: { userId } },
  );
  return response.data;
}

// The per-field errors of a 400 draft rejection, or null when the error
// carries none (network failure, other status, no fieldErrors in the body).
export function getDraftFieldErrors(err: unknown): DraftFieldError[] | null {
  if (axios.isAxiosError(err)) {
    const fieldErrors = err.response?.data?.fieldErrors;
    if (Array.isArray(fieldErrors)) return fieldErrors as DraftFieldError[];
  }
  return null;
}
