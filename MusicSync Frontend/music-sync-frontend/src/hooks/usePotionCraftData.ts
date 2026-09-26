import { useEffect, useState } from "react";
import {
  getIngredientHoldings,
  getRecipes,
} from "@/services/potionCraftService";
import { PlayerIngredientDTO, RecipeDTO } from "@/types/PotionCraftTypes";
import { loadAuthData } from "@/utils/storage";

export function usePotionCraftData(campaignId: number) {
  const [recipes, setRecipes] = useState<RecipeDTO[]>([]);
  const [ingredients, setIngredients] = useState<PlayerIngredientDTO[]>([]);
  const [userId, setUserId] = useState<number | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (Number.isNaN(campaignId)) {
      setError("Invalid campaign.");
      setLoading(false);
      return;
    }

    let cancelled = false;

    async function load() {
      setLoading(true);
      setError(null);

      const auth = await loadAuthData();
      if (cancelled) return;
      if (!auth) {
        setError("Not logged in.");
        setLoading(false);
        return;
      }
      setUserId(auth.id);

      try {
        const [recipeResult, ingredientResult] = await Promise.all([
          getRecipes(String(campaignId), auth.id),
          getIngredientHoldings(String(campaignId), auth.id),
        ]);
        if (cancelled) return;
        setRecipes(recipeResult);
        setIngredients(ingredientResult);
      } catch (err) {
        console.error("Failed to load PotionCraft data:", err);
        if (!cancelled) setError("Failed to load PotionCraft data.");
      } finally {
        if (!cancelled) setLoading(false);
      }
    }

    load();

    return () => {
      cancelled = true;
    };
  }, [campaignId]);

  function updateRecipe(
    recipeId: number,
    patch: Pick<RecipeDTO, "learned" | "learnedAmount">,
  ) {
    setRecipes((prev) =>
      prev.map((r) => (r.id === recipeId ? { ...r, ...patch } : r)),
    );
  }

  async function refetchIngredients() {
    if (userId === null || Number.isNaN(campaignId)) return;
    try {
      const result = await getIngredientHoldings(String(campaignId), userId);
      setIngredients(result);
    } catch (err) {
      console.error("Failed to refresh ingredient holdings:", err);
    }
  }

  return {
    recipes,
    ingredients,
    userId,
    loading,
    error,
    updateRecipe,
    refetchIngredients,
  };
}
