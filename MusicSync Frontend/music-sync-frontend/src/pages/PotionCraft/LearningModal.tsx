import { useState } from "react";
import { learnRecipe } from "@/services/potionCraftService";
import { DieType, RecipeDTO } from "@/types/PotionCraftTypes";
import DieBonusSelector from "./DieBonusSelector";

interface LearningModalProps {
  campaignId: number;
  userId: number;
  recipe: RecipeDTO;
  initialDie: DieType;
  initialBonus: number;
  onClose: () => void;
  onLearned: (patch: { learned: boolean; learnedAmount: number }) => void;
}

export default function LearningModal({
  campaignId,
  userId,
  recipe,
  initialDie,
  initialBonus,
  onClose,
  onLearned,
}: LearningModalProps) {
  const [die, setDie] = useState<DieType>(initialDie);
  const [bonus, setBonus] = useState(initialBonus);
  const [learnedAmount, setLearnedAmount] = useState(recipe.learnedAmount);
  const [learned, setLearned] = useState(recipe.learned);
  const [rolling, setRolling] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [lastRoll, setLastRoll] = useState<{
    roll: number;
    total: number;
  } | null>(null);

  const percent =
    recipe.dc > 0
      ? Math.min(100, Math.round((learnedAmount / recipe.dc) * 100))
      : 0;

  async function handleLearn() {
    setRolling(true);
    setError(null);
    try {
      const result = await learnRecipe(String(campaignId), recipe.id, userId, {
        die,
        bonus,
      });
      setLearnedAmount(result.learnedAmount);
      setLearned(result.learned);
      setLastRoll({ roll: result.roll, total: result.total });
      onLearned({
        learned: result.learned,
        learnedAmount: result.learnedAmount,
      });
    } catch (err) {
      console.error("Failed to learn recipe:", err);
      setError("Failed to roll. Try again.");
    } finally {
      setRolling(false);
    }
  }

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/80">
      <div className="w-[420px] border border-black bg-[#151515] p-6 shadow-[inset_0_1px_0_rgba(255,255,255,0.05)]">
        <h2 className="mb-1 text-lg tracking-wide text-[#EDEDED]">Learning</h2>
        <p className="mb-4 text-sm text-gray-500">{recipe.name}</p>

        <DieBonusSelector
          die={die}
          bonus={bonus}
          onDieChange={setDie}
          onBonusChange={setBonus}
        />

        <div className="mt-4 h-3 w-full border border-black bg-[#0B0B0B]">
          <div
            className="h-full bg-indigo-600 transition-all duration-200"
            style={{ width: `${percent}%` }}
          />
        </div>
        <div className="mt-1 text-xs text-gray-500">
          {learnedAmount} / {recipe.dc}
        </div>

        {lastRoll && (
          <p className="mt-2 text-xs text-gray-500">
            Last roll: {lastRoll.roll} + {bonus} = {lastRoll.total}
          </p>
        )}

        {error && <p className="mt-2 text-xs text-red-500">{error}</p>}

        {learned && (
          <p className="mt-2 text-xs text-emerald-400">Recipe learned!</p>
        )}

        <div className="mt-4 flex justify-between gap-3">
          <button
            onClick={onClose}
            className="border border-[#2A2A2A] bg-[#111111] px-4 py-2 text-sm tracking-wide text-gray-400 transition hover:bg-[#1A1A1A]"
          >
            Back
          </button>
          <button
            onClick={handleLearn}
            disabled={learned || rolling}
            className="border border-[#2A2A2A] bg-indigo-700 px-4 py-2 text-sm tracking-wide text-white transition hover:bg-indigo-600 disabled:cursor-not-allowed disabled:bg-[#1A1A1A] disabled:text-gray-500"
          >
            {rolling ? "Rolling..." : "Learn 1 hour"}
          </button>
        </div>
      </div>
    </div>
  );
}
