import { api } from "@/services/authService";
import {
  LearnRequestDTO,
  LearnResponseDTO,
  PlayerIngredientDTO,
  RecipeDTO,
} from "@/types/PotionCraftTypes";

export async function getRecipes(
  campaignId: string,
  userId: number,
): Promise<RecipeDTO[]> {
  const response = await api.get<RecipeDTO[]>(
    `/api/potioncraft/${campaignId}/recipes`,
    { params: { userId } },
  );
  return response.data;
}

export async function getIngredientHoldings(
  campaignId: string,
  userId: number,
): Promise<PlayerIngredientDTO[]> {
  const response = await api.get<PlayerIngredientDTO[]>(
    `/api/potioncraft/${campaignId}/ingredients`,
    { params: { userId } },
  );
  return response.data;
}

export async function learnRecipe(
  campaignId: string,
  recipeId: number,
  userId: number,
  request: LearnRequestDTO,
): Promise<LearnResponseDTO> {
  const response = await api.post<LearnResponseDTO>(
    `/api/potioncraft/${campaignId}/recipes/${recipeId}/learn`,
    request,
    { params: { userId } },
  );
  return response.data;
}
