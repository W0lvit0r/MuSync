import { api } from "@/services/authService";
import {
  AddInventoryItemRequestDTO,
  CatalogItemDTO,
  CreateCatalogItemRequestDTO,
  InventoryItemDTO,
  ItemCategory,
  MoveToPartyRequestDTO,
  RemoveInventoryItemRequestDTO,
} from "@/types/InventoryTypes";

export async function getInventory(
  campaignId: number,
  targetUserId: number,
  requesterId: number,
): Promise<InventoryItemDTO[]> {
  const response = await api.get<InventoryItemDTO[]>(
    `/${campaignId}/inventory/${targetUserId}`,
    { params: { userId: requesterId } },
  );
  return response.data;
}

export async function getCatalog(
  campaignId: number,
  requesterId: number,
  category?: ItemCategory,
): Promise<CatalogItemDTO[]> {
  const response = await api.get<CatalogItemDTO[]>(`/${campaignId}/catalog`, {
    params: { userId: requesterId, category },
  });
  return response.data;
}

export async function createCatalogItem(
  campaignId: number,
  requesterId: number,
  dto: CreateCatalogItemRequestDTO,
): Promise<CatalogItemDTO> {
  const response = await api.post<CatalogItemDTO>(
    `/${campaignId}/catalog`,
    dto,
    { params: { userId: requesterId } },
  );
  return response.data;
}

export async function addInventoryItem(
  campaignId: number,
  targetUserId: number,
  requesterId: number,
  dto: AddInventoryItemRequestDTO,
): Promise<InventoryItemDTO> {
  const response = await api.post<InventoryItemDTO>(
    `/${campaignId}/inventory/${targetUserId}/items`,
    dto,
    { params: { userId: requesterId } },
  );
  return response.data;
}

export async function removeInventoryItem(
  campaignId: number,
  targetUserId: number,
  requesterId: number,
  dto: RemoveInventoryItemRequestDTO,
): Promise<InventoryItemDTO | null> {
  const response = await api.post<InventoryItemDTO | null>(
    `/${campaignId}/inventory/${targetUserId}/items/remove`,
    dto,
    { params: { userId: requesterId } },
  );
  return response.data;
}

export async function moveToParty(
  campaignId: number,
  targetUserId: number,
  catalogItemId: number,
  requesterId: number,
  dto: MoveToPartyRequestDTO,
): Promise<InventoryItemDTO> {
  const response = await api.put<InventoryItemDTO>(
    `/${campaignId}/inventory/${targetUserId}/items/${catalogItemId}`,
    dto,
    { params: { userId: requesterId } },
  );
  return response.data;
}
