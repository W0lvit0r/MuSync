import { useEffect, useState } from "react";
import { useCampaignSocket } from "@/context/CampaignSocketContext";
import { getPartyInventory } from "@/services/inventoryService";
import { getRecipes } from "@/services/potionCraftService";
import { initiateTeamUp } from "@/services/teamUpService";
import { RecipeDTO } from "@/types/PotionCraftTypes";
import arrowLeftIcon from "@/assets/left-arrow.png";
import arrowRightIcon from "@/assets/right-arrow.png";

interface BrewTogetherPanelProps {
  campaignId: number;
  dmUserId: number;
  // Bumped by the parent whenever a new recipe is created elsewhere on the
  // DM view (RecipeCreationPanel), so this panel's recipe list picks it up
  // without a page reload.
  refreshKey: number;
}

export default function BrewTogetherPanel({
  campaignId,
  dmUserId,
  refreshKey,
}: BrewTogetherPanelProps) {
  const { players } = useCampaignSocket();
  const availablePlayers = players.filter((p) => !p.dungeonMaster);

  const [selectedIds, setSelectedIds] = useState<number[]>([]);
  const [recipes, setRecipes] = useState<RecipeDTO[]>([]);
  const [recipeSearch, setRecipeSearch] = useState("");
  const [selectedRecipeId, setSelectedRecipeId] = useState<number | null>(
    null,
  );
  // playerId -> recipeId -> learned, populated lazily per selected player.
  const [learnedByPlayer, setLearnedByPlayer] = useState<
    Record<number, Record<number, boolean>>
  >({});
  const [ingredientsSufficient, setIngredientsSufficient] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [initiating, setInitiating] = useState(false);

  useEffect(() => {
    getRecipes(String(campaignId), dmUserId)
      .then(setRecipes)
      .catch((err) => {
        console.error("Failed to load recipes:", err);
        setError("Failed to load recipes.");
      });
  }, [campaignId, dmUserId, refreshKey]);

  // Lazily fetch each newly-selected player's own recipe list (for their
  // learned-status), caching by playerId so re-selecting doesn't refetch.
  useEffect(() => {
    const missing = selectedIds.filter((id) => !(id in learnedByPlayer));
    if (missing.length === 0) return;

    let cancelled = false;
    Promise.all(
      missing.map((playerId) =>
        getRecipes(String(campaignId), playerId).then((result) => {
          const byRecipe: Record<number, boolean> = {};
          for (const r of result) byRecipe[r.id] = r.learned;
          return [playerId, byRecipe] as const;
        }),
      ),
    )
      .then((entries) => {
        if (cancelled) return;
        setLearnedByPlayer((prev) => {
          const next = { ...prev };
          for (const [playerId, byRecipe] of entries) {
            next[playerId] = byRecipe;
          }
          return next;
        });
      })
      .catch((err) => {
        console.error("Failed to load player recipe progress:", err);
        if (!cancelled) setError("Failed to load player progress.");
      });

    return () => {
      cancelled = true;
    };
  }, [campaignId, selectedIds, learnedByPlayer]);

  const filteredRecipes = recipes.filter((r) =>
    r.name.toLowerCase().includes(recipeSearch.toLowerCase()),
  );
  const selectedRecipe = recipes.find((r) => r.id === selectedRecipeId) ?? null;

  const learnedValues =
    selectedRecipeId !== null
      ? selectedIds.map((id) => learnedByPlayer[id]?.[selectedRecipeId])
      : [];
  const learnedDataReady = learnedValues.every((v) => v !== undefined);
  const sameLearnedStatus = learnedDataReady && new Set(learnedValues).size <= 1;
  const everyoneLearned =
    learnedDataReady && learnedValues.length > 0 && learnedValues.every(Boolean);

  useEffect(() => {
    if (!everyoneLearned || !selectedRecipe) {
      setIngredientsSufficient(true);
      return;
    }
    let cancelled = false;
    getPartyInventory(campaignId, dmUserId)
      .then((partyInventory) => {
        if (cancelled) return;
        // Copies of attunable items are separate entries, so add them up.
        const sufficient = selectedRecipe.ingredients.every((ingredient) => {
          const held = partyInventory
            .filter((item) => item.catalogItem.id === ingredient.catalogItem.id)
            .reduce((sum, item) => sum + item.quantity, 0);
          return held >= ingredient.quantity;
        });
        setIngredientsSufficient(sufficient);
      })
      .catch((err) => {
        console.error("Failed to load party inventory:", err);
        if (!cancelled) setIngredientsSufficient(false);
      });
    return () => {
      cancelled = true;
    };
  }, [everyoneLearned, selectedRecipe, campaignId, dmUserId]);

  const canInitiate =
    selectedIds.length >= 2 &&
    selectedRecipeId !== null &&
    learnedDataReady &&
    sameLearnedStatus &&
    (!everyoneLearned || ingredientsSufficient);

  async function handleInitiate() {
    if (!canInitiate || selectedRecipeId === null) return;
    setInitiating(true);
    setError(null);
    try {
      await initiateTeamUp(String(campaignId), dmUserId, {
        recipeId: selectedRecipeId,
        participantUserIds: selectedIds,
      });
      setSelectedIds([]);
    } catch (err) {
      console.error("Failed to initiate Team-Up:", err);
      setError("Failed to initiate Team-Up.");
    } finally {
      setInitiating(false);
    }
  }

  return (
    <div className="border border-[#1E1E1E] bg-[#111111] p-4">
      <h2 className="mb-3 text-lg tracking-wide text-[#EDEDED]">
        Brew Together
      </h2>

      <div className="flex gap-4">
        <div className="h-64 flex-1 overflow-y-auto border border-black bg-[#0B0B0B] p-2">
          <p className="mb-2 text-center text-xs tracking-wide text-gray-500">
            Available Players
          </p>
          {availablePlayers
            .filter((p) => !selectedIds.includes(p.userId))
            .map((player) => (
              <div
                key={player.userId}
                className="mb-1 flex items-center justify-between border border-black bg-[#111111] px-2 py-1"
              >
                <span className="text-sm text-[#EDEDED]">{player.name}</span>
                <button
                  onClick={() =>
                    setSelectedIds((prev) => [...prev, player.userId])
                  }
                  className="border border-black bg-[#151515] px-2 py-0.5 hover:bg-[#1E1E1E]"
                >
                  <img
                    src={arrowRightIcon}
                    alt="Add"
                    className="pointer-events-none h-4 w-4 brightness-125 contrast-125 invert"
                  />
                </button>
              </div>
            ))}
        </div>

        <div className="h-64 flex-1 overflow-y-auto border border-black bg-[#0B0B0B] p-2">
          <p className="mb-2 text-center text-xs tracking-wide text-gray-500">
            Selected for Team-Up
          </p>
          {selectedIds.map((id) => {
            const player = players.find((p) => p.userId === id);
            return (
              <div
                key={id}
                className="mb-1 flex items-center justify-between border border-black bg-[#111111] px-2 py-1"
              >
                <button
                  onClick={() =>
                    setSelectedIds((prev) => prev.filter((pid) => pid !== id))
                  }
                  className="border border-black bg-[#151515] px-2 py-0.5 hover:bg-[#1E1E1E]"
                >
                  <img
                    src={arrowLeftIcon}
                    alt="Remove"
                    className="pointer-events-none h-4 w-4 brightness-125 contrast-125 invert"
                  />
                </button>
                <span className="text-sm text-[#EDEDED]">
                  {player?.name ?? `Player #${id}`}
                </span>
              </div>
            );
          })}
        </div>
      </div>

      <div className="mt-4">
        <input
          value={recipeSearch}
          onChange={(e) => setRecipeSearch(e.target.value)}
          placeholder="Search recipes..."
          className="w-full border border-black bg-[#0B0B0B] px-3 py-2 text-sm text-[#EDEDED]"
        />
        <div className="mt-2 max-h-32 overflow-y-auto border border-black bg-[#0B0B0B]">
          {filteredRecipes.map((recipe) => (
            <button
              key={recipe.id}
              onClick={() => setSelectedRecipeId(recipe.id)}
              className={`block w-full px-3 py-2 text-left text-sm transition ${
                selectedRecipeId === recipe.id
                  ? "bg-[#1E1E1E] text-[#EDEDED]"
                  : "text-gray-400 hover:bg-[#161616]"
              }`}
            >
              {recipe.name}
            </button>
          ))}
        </div>
      </div>

      {error && <p className="mt-2 text-sm text-red-400">{error}</p>}

      <div className="mt-4 flex justify-end">
        <button
          onClick={handleInitiate}
          disabled={!canInitiate || initiating}
          className="border border-[#2A2A2A] bg-indigo-700 px-4 py-2 text-sm tracking-wide text-white transition hover:bg-indigo-600 disabled:cursor-not-allowed disabled:bg-[#1A1A1A] disabled:text-gray-500"
        >
          {initiating ? "Initiating..." : "Initiate Team-Up"}
        </button>
      </div>
    </div>
  );
}
