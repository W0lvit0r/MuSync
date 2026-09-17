import { api } from "@/services/authService";
import {
  stripAttackOnlyFields,
  stripIrrelevantEffectFields,
} from "@/services/classesService";
import {
  ActionRequestDTO,
  EffectRequestDTO,
  EffectType,
  PassiveRequestDTO,
} from "@/types/ClassesTypes";
import {
  AddInventoryItemRequestDTO,
  BaseArmorDTO,
  BaseWeaponDTO,
  CatalogFilters,
  CatalogItemDTO,
  CatalogItemRequestDTO,
  CharacterActionDTO,
  InventoryCharacterDTO,
  InventoryItemDTO,
} from "@/types/InventoryTypes";

// Routes follow items-inventory-api.md. Every mutation returns the full
// refreshed parent: the CatalogItemDTO for item routes, the character's
// whole inventory for inventory routes.

// --- Base equipment (routes 1, 2) ------------------------------------------

export async function getBaseArmors(campaignId: number, userId: number): Promise<BaseArmorDTO[]> {
  const response = await api.get<BaseArmorDTO[]>(`/${campaignId}/base-armors`, {
    params: { userId },
  });
  return response.data;
}

export async function getBaseWeapons(campaignId: number, userId: number): Promise<BaseWeaponDTO[]> {
  const response = await api.get<BaseWeaponDTO[]>(`/${campaignId}/base-weapons`, {
    params: { userId },
  });
  return response.data;
}

// --- Catalog (routes 3-7) --------------------------------------------------

export async function getCatalog(
  campaignId: number,
  userId: number,
  filters: CatalogFilters = {},
): Promise<CatalogItemDTO[]> {
  const response = await api.get<CatalogItemDTO[]>(`/${campaignId}/catalog`, {
    params: { userId, ...filters },
  });
  return response.data;
}

export async function getCatalogItem(
  campaignId: number,
  userId: number,
  itemId: number,
): Promise<CatalogItemDTO> {
  const response = await api.get<CatalogItemDTO>(`/${campaignId}/catalog/${itemId}`, {
    params: { userId },
  });
  return response.data;
}

export async function createCatalogItem(
  campaignId: number,
  userId: number,
  dto: CatalogItemRequestDTO,
): Promise<CatalogItemDTO> {
  const response = await api.post<CatalogItemDTO>(`/${campaignId}/catalog`, dto, {
    params: { userId },
  });
  return response.data;
}

export async function updateCatalogItem(
  campaignId: number,
  userId: number,
  itemId: number,
  dto: CatalogItemRequestDTO,
): Promise<CatalogItemDTO> {
  const response = await api.put<CatalogItemDTO>(`/${campaignId}/catalog/${itemId}`, dto, {
    params: { userId },
  });
  return response.data;
}

// Answers 200 with an empty body.
export async function deleteCatalogItem(
  campaignId: number,
  userId: number,
  itemId: number,
): Promise<void> {
  await api.delete(`/${campaignId}/catalog/${itemId}`, { params: { userId } });
}

// --- Item actions, passives and effects (routes 8-10) ------------------------

function itemPath(campaignId: number, itemId: number): string {
  return `/${campaignId}/catalog/${itemId}`;
}

export async function createItemAction(
  campaignId: number,
  userId: number,
  itemId: number,
  dto: ActionRequestDTO,
): Promise<CatalogItemDTO> {
  const response = await api.post<CatalogItemDTO>(
    `${itemPath(campaignId, itemId)}/actions`,
    stripAttackOnlyFields(dto),
    { params: { userId } },
  );
  return response.data;
}

// PUT replaces the whole action: requiresAttunement / attackModifier must be
// sent every time or the BE resets them.
export async function updateItemAction(
  campaignId: number,
  userId: number,
  itemId: number,
  actionId: number,
  dto: ActionRequestDTO,
): Promise<CatalogItemDTO> {
  const response = await api.put<CatalogItemDTO>(
    `${itemPath(campaignId, itemId)}/actions/${actionId}`,
    stripAttackOnlyFields(dto),
    { params: { userId } },
  );
  return response.data;
}

export async function deleteItemAction(
  campaignId: number,
  userId: number,
  itemId: number,
  actionId: number,
): Promise<CatalogItemDTO> {
  const response = await api.delete<CatalogItemDTO>(
    `${itemPath(campaignId, itemId)}/actions/${actionId}`,
    { params: { userId } },
  );
  return response.data;
}

export async function createItemPassive(
  campaignId: number,
  userId: number,
  itemId: number,
  dto: PassiveRequestDTO,
): Promise<CatalogItemDTO> {
  const response = await api.post<CatalogItemDTO>(
    `${itemPath(campaignId, itemId)}/passives`,
    dto,
    { params: { userId } },
  );
  return response.data;
}

export async function updateItemPassive(
  campaignId: number,
  userId: number,
  itemId: number,
  passiveId: number,
  dto: PassiveRequestDTO,
): Promise<CatalogItemDTO> {
  const response = await api.put<CatalogItemDTO>(
    `${itemPath(campaignId, itemId)}/passives/${passiveId}`,
    dto,
    { params: { userId } },
  );
  return response.data;
}

export async function deleteItemPassive(
  campaignId: number,
  userId: number,
  itemId: number,
  passiveId: number,
): Promise<CatalogItemDTO> {
  const response = await api.delete<CatalogItemDTO>(
    `${itemPath(campaignId, itemId)}/passives/${passiveId}`,
    { params: { userId } },
  );
  return response.data;
}

export async function createItemEffect(
  campaignId: number,
  userId: number,
  itemId: number,
  passiveId: number,
  dto: EffectRequestDTO,
): Promise<CatalogItemDTO> {
  const response = await api.post<CatalogItemDTO>(
    `${itemPath(campaignId, itemId)}/passives/${passiveId}/effects`,
    stripIrrelevantEffectFields(dto),
    { params: { userId } },
  );
  return response.data;
}

export async function updateItemEffect(
  campaignId: number,
  userId: number,
  itemId: number,
  passiveId: number,
  effectType: EffectType,
  effectId: number,
  dto: EffectRequestDTO,
): Promise<CatalogItemDTO> {
  const response = await api.put<CatalogItemDTO>(
    `${itemPath(campaignId, itemId)}/passives/${passiveId}/effects/${effectType}/${effectId}`,
    stripIrrelevantEffectFields(dto),
    { params: { userId } },
  );
  return response.data;
}

export async function deleteItemEffect(
  campaignId: number,
  userId: number,
  itemId: number,
  passiveId: number,
  effectType: EffectType,
  effectId: number,
): Promise<CatalogItemDTO> {
  const response = await api.delete<CatalogItemDTO>(
    `${itemPath(campaignId, itemId)}/passives/${passiveId}/effects/${effectType}/${effectId}`,
    { params: { userId } },
  );
  return response.data;
}

// --- Character inventory (routes 11-17) --------------------------------------

export async function getInventoryCharacters(
  campaignId: number,
  userId: number,
): Promise<InventoryCharacterDTO[]> {
  const response = await api.get<InventoryCharacterDTO[]>(
    `/${campaignId}/inventory/characters`,
    { params: { userId } },
  );
  return response.data;
}

function inventoryPath(campaignId: number, characterId: number): string {
  return `/${campaignId}/characters/${characterId}/inventory`;
}

export async function getCharacterInventory(
  campaignId: number,
  userId: number,
  characterId: number,
): Promise<InventoryItemDTO[]> {
  const response = await api.get<InventoryItemDTO[]>(inventoryPath(campaignId, characterId), {
    params: { userId },
  });
  return response.data;
}

// 200, not 201: it may only raise the quantity of an existing stack.
export async function addInventoryItem(
  campaignId: number,
  userId: number,
  characterId: number,
  dto: AddInventoryItemRequestDTO,
): Promise<InventoryItemDTO[]> {
  const response = await api.post<InventoryItemDTO[]>(
    inventoryPath(campaignId, characterId),
    dto,
    { params: { userId } },
  );
  return response.data;
}

export async function removeInventoryEntry(
  campaignId: number,
  userId: number,
  characterId: number,
  entryId: number,
  quantity: number,
): Promise<InventoryItemDTO[]> {
  const response = await api.post<InventoryItemDTO[]>(
    `${inventoryPath(campaignId, characterId)}/${entryId}/remove`,
    { quantity },
    { params: { userId } },
  );
  return response.data;
}

// Returns the character's inventory, not the party's.
export async function moveEntryToParty(
  campaignId: number,
  userId: number,
  characterId: number,
  entryId: number,
  quantity: number,
): Promise<InventoryItemDTO[]> {
  const response = await api.post<InventoryItemDTO[]>(
    `${inventoryPath(campaignId, characterId)}/${entryId}/move-to-party`,
    { quantity },
    { params: { userId } },
  );
  return response.data;
}

export async function setEntryAttunement(
  campaignId: number,
  userId: number,
  characterId: number,
  entryId: number,
  attuned: boolean,
): Promise<InventoryItemDTO[]> {
  const response = await api.put<InventoryItemDTO[]>(
    `${inventoryPath(campaignId, characterId)}/${entryId}/attunement`,
    { attuned },
    { params: { userId } },
  );
  return response.data;
}

export async function getPartyInventory(
  campaignId: number,
  userId: number,
): Promise<InventoryItemDTO[]> {
  const response = await api.get<InventoryItemDTO[]>(`/${campaignId}/party-inventory`, {
    params: { userId },
  });
  return response.data;
}

// --- Character actions (route 18) ------------------------------------------

export async function getCharacterActions(
  campaignId: number,
  userId: number,
  characterId: number,
): Promise<CharacterActionDTO[]> {
  const response = await api.get<CharacterActionDTO[]>(
    `/${campaignId}/characters/${characterId}/actions`,
    { params: { userId } },
  );
  return response.data;
}
