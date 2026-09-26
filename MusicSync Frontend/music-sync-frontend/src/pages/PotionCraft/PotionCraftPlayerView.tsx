import { useState } from "react";
import { useNavigate } from "react-router-dom";
import { usePotionCraftData } from "@/hooks/usePotionCraftData";
import { DieType, RecipeDTO } from "@/types/PotionCraftTypes";
import IngredientListPanel from "./IngredientListPanel";
import RecipeCard from "./RecipeCard";
import DieBonusSelector from "./DieBonusSelector";
import LearningModal from "./LearningModal";
import BrewingModal from "./BrewingModal";

interface PotionCraftPlayerViewProps {
  campaignId: number;
  isOwner: string;
}

export default function PotionCraftPlayerView({
  campaignId,
  isOwner,
}: PotionCraftPlayerViewProps) {
  const navigate = useNavigate();
  const {
    recipes,
    ingredients,
    userId,
    loading,
    error,
    updateRecipe,
    refetchIngredients,
  } = usePotionCraftData(campaignId);

  const [die, setDie] = useState<DieType>("D4");
  const [bonus, setBonus] = useState(0);
  const [learningRecipe, setLearningRecipe] = useState<RecipeDTO | null>(
    null,
  );
  const [brewingRecipe, setBrewingRecipe] = useState<RecipeDTO | null>(null);

  return (
    <div className="flex min-h-screen flex-col bg-[#0B0B0B] text-[#EDEDED]">
      <div className="flex items-center justify-between border-b border-[#1E1E1E] px-8 py-5">
        <div>
          <h1 className="text-2xl tracking-wide">PotionCraft</h1>
          <p className="mt-0.5 text-sm text-gray-500">Campaign #{campaignId}</p>
        </div>
        <button
          onClick={() => navigate(`/homepage/${campaignId}/${isOwner}`)}
          className="border border-[#2A2A2A] bg-[#111111] px-4 py-2 text-sm tracking-wide text-gray-400 transition hover:bg-[#1A1A1A]"
        >
          Back
        </button>
      </div>

      <DieBonusSelector
        die={die}
        bonus={bonus}
        onDieChange={setDie}
        onBonusChange={setBonus}
      />

      {loading ? (
        <div className="flex flex-1 items-center justify-center">
          <p className="text-gray-600">Loading...</p>
        </div>
      ) : error ? (
        <div className="flex flex-1 items-center justify-center">
          <p className="text-red-500">{error}</p>
        </div>
      ) : (
        <div className="flex flex-1">
          <IngredientListPanel ingredients={ingredients} />
          <div className="flex-1 overflow-y-auto p-6">
            {recipes.length === 0 ? (
              <p className="text-gray-600">No recipes yet.</p>
            ) : (
              <div className="grid grid-cols-1 gap-4 md:grid-cols-2 xl:grid-cols-3">
                {recipes.map((recipe) => (
                  <RecipeCard
                    key={recipe.id}
                    recipe={recipe}
                    onLearnClick={setLearningRecipe}
                    onBrewClick={setBrewingRecipe}
                  />
                ))}
              </div>
            )}
          </div>
        </div>
      )}

      {learningRecipe && userId !== null && (
        <LearningModal
          campaignId={campaignId}
          userId={userId}
          recipe={learningRecipe}
          initialDie={die}
          initialBonus={bonus}
          onClose={() => setLearningRecipe(null)}
          onLearned={(patch) => updateRecipe(learningRecipe.id, patch)}
        />
      )}

      {brewingRecipe && userId !== null && (
        <BrewingModal
          campaignId={campaignId}
          userId={userId}
          recipe={brewingRecipe}
          initialDie={die}
          initialBonus={bonus}
          onClose={() => {
            setBrewingRecipe(null);
            refetchIngredients();
          }}
        />
      )}
    </div>
  );
}
