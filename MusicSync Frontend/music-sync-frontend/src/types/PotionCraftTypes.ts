// Mirrors org.wolvitor.enums.ItemCategory. Re-declared here (not imported
// from InventoryTypes.ts) — see FE-1 plan's Global Constraints for why.
export type ItemCategory =
  | "GEAR"
  | "MAGIC_ITEMS"
  | "SPELLSCROLLS"
  | "INGREDIENTS"
  | "MISC";

// Mirrors org.wolvitor.dtos.common.CatalogItemDTO. `id` is `number` (backend
// Long), unlike InventoryTypes.ts's CatalogItemDTO.
export interface CatalogItemDTO {
  id: number;
  name: string;
  description?: string;
  category: ItemCategory;
  rarity?: string;
  weight?: number;
}

// Mirrors org.wolvitor.enums.DieType.
export type DieType = "D4" | "D6" | "D8" | "D10";

export const ALL_DIE_TYPES: DieType[] = ["D4", "D6", "D8", "D10"];

// Mirrors org.wolvitor.dtos.PotionCraft.RecipeIngredientDTO.
export interface RecipeIngredientDTO {
  catalogItem: CatalogItemDTO;
  quantity: number;
}

// Mirrors org.wolvitor.dtos.PotionCraft.RecipeDTO (returned by
// GET /api/potioncraft/{campaignId}/recipes).
export interface RecipeDTO {
  id: number;
  name: string;
  itemResult: CatalogItemDTO;
  hours: number;
  dc: number;
  learned: boolean;
  learnedAmount: number;
  ingredients: RecipeIngredientDTO[];
}

// Mirrors org.wolvitor.dtos.PotionCraft.PlayerIngredientDTO (returned by
// GET /api/potioncraft/{campaignId}/ingredients).
export interface PlayerIngredientDTO {
  catalogItem: CatalogItemDTO;
  quantity: number;
}

// Mirrors org.wolvitor.dtos.PotionCraft.LearnRequestDTO (request body for
// POST .../recipes/{recipeId}/learn).
export interface LearnRequestDTO {
  die: DieType;
  bonus: number;
}

// Mirrors org.wolvitor.dtos.PotionCraft.LearnResponseDTO.
export interface LearnResponseDTO {
  roll: number;
  total: number;
  learnedAmount: number;
  learned: boolean;
}

// Mirrors org.wolvitor.enums.BrewOutcome.
export type BrewOutcome = "SUCCESS" | "FAILED" | "IN_PROGRESS";

// Mirrors org.wolvitor.dtos.PotionCraft.BrewRollRequestDTO (request body for
// POST .../brew/{sessionId}/roll).
export interface BrewRollRequestDTO {
  die: DieType;
  bonus: number;
}

// Mirrors org.wolvitor.dtos.PotionCraft.BrewStartResponseDTO (response for
// POST .../recipes/{recipeId}/brew/start).
export interface BrewStartResponseDTO {
  sessionId: number;
  investedHours: number;
  brewingProgress: number;
  hours: number;
  dc: number;
}

// Mirrors org.wolvitor.dtos.PotionCraft.BrewRollResponseDTO. `resultItem` is
// only populated by the backend when `outcome === "SUCCESS"`, null otherwise
// (see BrewService.roll).
export interface BrewRollResponseDTO {
  roll: number;
  total: number;
  brewingProgress: number;
  investedHours: number;
  outcome: BrewOutcome;
  resultItem: CatalogItemDTO | null;
}

// Mirrors org.wolvitor.dtos.PotionCraft.CreateRecipeIngredientRequestDTO.
export interface CreateRecipeIngredientRequestDTO {
  catalogItemId: number;
  quantity: number;
}

// Mirrors org.wolvitor.dtos.PotionCraft.CreateRecipeRequestDTO (request body
// for POST .../recipes). Validated server-side in RecipeService.createRecipe:
// name non-blank, hours/dc >= 1, itemResultCatalogItemId required, 1-6
// ingredients with distinct catalogItemIds and quantity >= 1 each.
export interface CreateRecipeRequestDTO {
  name: string;
  ingredients: CreateRecipeIngredientRequestDTO[];
  hours: number;
  dc: number;
  itemResultCatalogItemId: number;
}
